package com.example.data.voice

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.data.firebase.VoicePeer
import com.example.data.firebase.VoiceSignal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class VoiceEngineState(
    val isActive: Boolean = false,
    val isConnecting: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val connectedPeerUids: Set<String> = emptySet(),
    val errorMessage: String? = null
)

class VoiceChatManager(
    context: Context,
    private val onSendSignal: (toUid: String, kind: String, sdp: String, sdpMid: String, sdpMLineIndex: Int, sessionNonce: Long) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LudoVoiceWebRTC").apply { isDaemon = true }
    }

    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private var localUid: String = ""
    private var localSessionNonce: Long = 0L
    private var previousAudioMode: Int? = null
    private var previousSpeakerState: Boolean? = null

    private data class PeerSession(
        val remoteUid: String,
        val remoteSessionNonce: Long,
        val peerConnection: PeerConnection,
        val pendingRemoteIce: MutableList<IceCandidate> = mutableListOf(),
        var remoteDescriptionSet: Boolean = false,
        var offerSent: Boolean = false,
        var isConnected: Boolean = false
    )

    private val peerSessions = mutableMapOf<String, PeerSession>()

    fun start(uid: String, sessionNonce: Long, initialMuted: Boolean, initialSpeakerOn: Boolean) {
        executor.execute {
            runCatching {
                stopInternal()
                ensureWebRtcInitialized(appContext)

                localUid = uid
                localSessionNonce = sessionNonce

                configureAudioRouting(speakerOn = initialSpeakerOn)

                val adm = JavaAudioDeviceModule.builder(appContext)
                    .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
                    .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
                    .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                        override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                            Log.w(TAG, "AudioRecord init warning: $errorMessage")
                        }

                        override fun onWebRtcAudioRecordStartError(
                            errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                            errorMessage: String?
                        ) {
                            Log.w(TAG, "AudioRecord start warning ($errorCode): $errorMessage")
                        }

                        override fun onWebRtcAudioRecordError(errorMessage: String?) {
                            Log.w(TAG, "AudioRecord runtime warning: $errorMessage")
                        }
                    })
                    .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                        override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                            Log.w(TAG, "AudioTrack init warning: $errorMessage")
                        }

                        override fun onWebRtcAudioTrackStartError(
                            errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                            errorMessage: String?
                        ) {
                            Log.w(TAG, "AudioTrack start warning ($errorCode): $errorMessage")
                        }

                        override fun onWebRtcAudioTrackError(errorMessage: String?) {
                            Log.w(TAG, "AudioTrack runtime warning: $errorMessage")
                        }
                    })
                    .createAudioDeviceModule()
                audioDeviceModule = adm

                val peerFactory = PeerConnectionFactory.builder()
                    .setAudioDeviceModule(adm)
                    .createPeerConnectionFactory()
                factory = peerFactory

                val audioConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                }
                val source = peerFactory.createAudioSource(audioConstraints)
                audioSource = source
                val track = peerFactory.createAudioTrack("ludo_mic_$uid", source).apply {
                    setEnabled(!initialMuted)
                }
                localAudioTrack = track

                _state.value = VoiceEngineState(
                    isActive = true,
                    isConnecting = false,
                    isMuted = initialMuted,
                    isSpeakerOn = initialSpeakerOn,
                    connectedPeerUids = emptySet(),
                    errorMessage = null
                )
            }.onFailure { err ->
                Log.e(TAG, "Failed to start WebRTC voice chat", err)
                stopInternal()
                _state.value = VoiceEngineState(
                    isActive = false,
                    isConnecting = false,
                    isMuted = initialMuted,
                    isSpeakerOn = initialSpeakerOn,
                    errorMessage = err.localizedMessage ?: "Voice audio unavailable on this device"
                )
            }
        }
    }

    fun syncPeers(remotePeers: List<VoicePeer>) {
        executor.execute {
            if (!_state.value.isActive || factory == null || localUid.isBlank()) return@execute

            val activeRemoteByUid = remotePeers
                .filter { it.uid.isNotBlank() && it.uid != localUid && it.voiceJoined }
                .associateBy { it.uid }

            // Close peers that left voice
            val toRemove = peerSessions.keys.filter { it !in activeRemoteByUid }
            toRemove.forEach { uid ->
                peerSessions.remove(uid)?.peerConnection?.close()
            }

            // Create/renegotiate peers that are joined
            activeRemoteByUid.values.forEach { peer ->
                val existing = peerSessions[peer.uid]
                if (existing != null && existing.remoteSessionNonce != peer.sessionNonce) {
                    existing.peerConnection.close()
                    peerSessions.remove(peer.uid)
                }
                val session = peerSessions[peer.uid] ?: createPeerSession(peer.uid, peer.sessionNonce)
                if (session != null && localUid < peer.uid && !session.offerSent) {
                    session.offerSent = true
                    initiateOffer(session)
                }
            }

            publishConnectedPeers()
        }
    }

    fun handleIncomingSignal(signal: VoiceSignal) {
        executor.execute {
            if (!_state.value.isActive || factory == null || localUid.isBlank()) return@execute
            if (signal.fromUid.isBlank() || signal.fromUid == localUid) return@execute

            val remoteUid = signal.fromUid
            val session = peerSessions[remoteUid]
                ?: createPeerSession(remoteUid, signal.sessionNonce)
                ?: return@execute

            when (signal.kind) {
                "OFFER" -> {
                    val sdp = SessionDescription(SessionDescription.Type.OFFER, signal.sdp)
                    session.peerConnection.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            executor.execute {
                                session.remoteDescriptionSet = true
                                flushPendingIce(session)
                                createAndSendAnswer(session)
                            }
                        }

                        override fun onSetFailure(error: String?) {
                            Log.w(TAG, "setRemoteDescription(OFFER) failed for $remoteUid: $error")
                        }
                    }, sdp)
                }

                "ANSWER" -> {
                    val sdp = SessionDescription(SessionDescription.Type.ANSWER, signal.sdp)
                    session.peerConnection.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            executor.execute {
                                session.remoteDescriptionSet = true
                                flushPendingIce(session)
                            }
                        }

                        override fun onSetFailure(error: String?) {
                            Log.w(TAG, "setRemoteDescription(ANSWER) failed for $remoteUid: $error")
                        }
                    }, sdp)
                }

                "ICE" -> {
                    val candidate = IceCandidate(
                        signal.sdpMid,
                        signal.sdpMLineIndex.toInt().coerceAtLeast(0),
                        signal.sdp
                    )
                    if (session.remoteDescriptionSet) {
                        session.peerConnection.addIceCandidate(candidate)
                    } else {
                        session.pendingRemoteIce += candidate
                    }
                }
            }
        }
    }

    fun setMuted(muted: Boolean) {
        executor.execute {
            runCatching { localAudioTrack?.setEnabled(!muted) }
            _state.update { it.copy(isMuted = muted) }
        }
    }

    fun setSpeakerphone(speakerOn: Boolean) {
        executor.execute {
            applySpeakerRouting(speakerOn)
            _state.update { it.copy(isSpeakerOn = speakerOn) }
        }
    }

    fun stop() {
        executor.execute {
            stopInternal()
            _state.value = VoiceEngineState(
                isActive = false,
                isConnecting = false,
                isMuted = false,
                isSpeakerOn = _state.value.isSpeakerOn,
                connectedPeerUids = emptySet(),
                errorMessage = null
            )
        }
    }

    fun release() {
        executor.execute {
            stopInternal()
        }
        executor.shutdown()
    }

    private fun stopInternal() {
        peerSessions.values.forEach { session ->
            runCatching { session.peerConnection.close() }
        }
        peerSessions.clear()

        runCatching { localAudioTrack?.setEnabled(false) }
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null

        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { factory?.dispose() }
        factory = null

        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null

        restoreAudioRouting()
        localUid = ""
    }

    private fun createPeerSession(remoteUid: String, remoteNonce: Long): PeerSession? {
        val peerFactory = factory ?: return null
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        lateinit var sessionRef: PeerSession
        val pc = peerFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                executor.execute {
                    val active = newState == PeerConnection.IceConnectionState.CONNECTED ||
                        newState == PeerConnection.IceConnectionState.COMPLETED
                    peerSessions[remoteUid]?.let { existing ->
                        existing.isConnected = active
                        publishConnectedPeers()
                    }
                }
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                executor.execute {
                    val active = newState == PeerConnection.PeerConnectionState.CONNECTED
                    if (newState == PeerConnection.PeerConnectionState.CONNECTED ||
                        newState == PeerConnection.PeerConnectionState.DISCONNECTED ||
                        newState == PeerConnection.PeerConnectionState.FAILED ||
                        newState == PeerConnection.PeerConnectionState.CLOSED
                    ) {
                        peerSessions[remoteUid]?.let { existing ->
                            existing.isConnected = active
                            publishConnectedPeers()
                        }
                    }
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                val nonceSnapshot = localSessionNonce
                onSendSignal(
                    remoteUid,
                    "ICE",
                    candidate.sdp.orEmpty(),
                    candidate.sdpMid.orEmpty(),
                    candidate.sdpMLineIndex,
                    nonceSnapshot
                )
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) {
                stream?.audioTracks?.forEach { track ->
                    runCatching { track.setEnabled(true) }
                }
            }

            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dataChannel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                (receiver?.track() as? AudioTrack)?.let { track ->
                    runCatching { track.setEnabled(true) }
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                (transceiver?.receiver?.track() as? AudioTrack)?.let { track ->
                    runCatching { track.setEnabled(true) }
                }
            }
        }) ?: return null

        localAudioTrack?.let { track ->
            pc.addTrack(track, listOf("ludo_voice_stream"))
        }

        sessionRef = PeerSession(
            remoteUid = remoteUid,
            remoteSessionNonce = remoteNonce,
            peerConnection = pc
        )
        peerSessions[remoteUid] = sessionRef
        return sessionRef
    }

    private fun initiateOffer(session: PeerSession) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        session.peerConnection.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                executor.execute {
                    session.peerConnection.setLocalDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            onSendSignal(
                                session.remoteUid,
                                "OFFER",
                                sdp.description,
                                "",
                                -1,
                                localSessionNonce
                            )
                        }
                    }, sdp)
                }
            }
        }, constraints)
    }

    private fun createAndSendAnswer(session: PeerSession) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        session.peerConnection.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                executor.execute {
                    session.peerConnection.setLocalDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            onSendSignal(
                                session.remoteUid,
                                "ANSWER",
                                sdp.description,
                                "",
                                -1,
                                localSessionNonce
                            )
                        }
                    }, sdp)
                }
            }
        }, constraints)
    }

    private fun flushPendingIce(session: PeerSession) {
        if (session.pendingRemoteIce.isEmpty()) return
        val iterator = session.pendingRemoteIce.iterator()
        while (iterator.hasNext()) {
            session.peerConnection.addIceCandidate(iterator.next())
            iterator.remove()
        }
    }

    private fun publishConnectedPeers() {
        val connected = peerSessions.values
            .filter { it.isConnected }
            .map { it.remoteUid }
            .toSet()
        _state.update { it.copy(connectedPeerUids = connected) }
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        val manager = audioManager ?: return
        runCatching {
            if (previousAudioMode == null) {
                previousAudioMode = manager.mode
            }
            if (previousSpeakerState == null) {
                @Suppress("DEPRECATION")
                previousSpeakerState = manager.isSpeakerphoneOn
            }
            manager.mode = AudioManager.MODE_IN_COMMUNICATION
            applySpeakerRouting(speakerOn)
        }
    }

    private fun applySpeakerRouting(speakerOn: Boolean) {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = manager.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    manager.setCommunicationDevice(device)
                } else if (!speakerOn) {
                    manager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                manager.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun restoreAudioRouting() {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.clearCommunicationDevice()
            } else {
                previousSpeakerState?.let {
                    @Suppress("DEPRECATION")
                    manager.isSpeakerphoneOn = it
                }
            }
            previousAudioMode?.let { manager.mode = it }
        }
        previousAudioMode = null
        previousSpeakerState = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }

    private companion object {
        const val TAG = "VoiceChatManager"
        private val webrtcInitialized = AtomicBoolean(false)

        fun ensureWebRtcInitialized(context: Context) {
            if (webrtcInitialized.compareAndSet(false, true)) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
            }
        }
    }
}
