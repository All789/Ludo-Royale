package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LudoRepository
import com.example.data.firebase.OnlineRoom
import com.example.data.firebase.RoomChatMessage
import com.example.data.firebase.VoicePeer
import com.example.data.voice.VoiceChatManager
import com.example.data.voice.VoiceEngineState
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.TurnPhase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class OnlineGameViewModel(
    appContext: Context,
    private val repository: LudoRepository,
    private val currentUserId: String,
    private val currentUserName: String,
    private val roomId: String
) : ViewModel() {

    private val _isDiceRolling = MutableStateFlow(false)
    val isDiceRolling: StateFlow<Boolean> = _isDiceRolling.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _latestToastChat = MutableStateFlow<RoomChatMessage?>(null)
    val latestToastChat: StateFlow<RoomChatMessage?> = _latestToastChat.asStateFlow()

    private var statsRecorded = false
    private var voiceSessionNonce = System.currentTimeMillis() / 1000L
    private var signalCollectJob: Job? = null
    private var peerSyncJob: Job? = null
    private var chatBubbleJob: Job? = null
    private var lastShownMessageId: String? = null
    private var chatInitialized = false
    private val processedSignalIds = LinkedHashSet<String>()

    private val voiceManager = VoiceChatManager(
        context = appContext,
        onSendSignal = { toUid, kind, sdp, sdpMid, sdpMLineIndex, sessionNonce ->
            viewModelScope.launch {
                repository.sendVoiceSignal(
                    roomId = roomId,
                    toUid = toUid,
                    kind = kind,
                    sdp = sdp,
                    sdpMid = sdpMid,
                    sdpMLineIndex = sdpMLineIndex,
                    sessionNonce = sessionNonce
                )
            }
        }
    )

    val voiceState: StateFlow<VoiceEngineState> = voiceManager.state

    val voicePeers: StateFlow<List<VoicePeer>> = repository.observeVoicePeers(roomId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing voice peers in $roomId", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val chatMessages: StateFlow<List<RoomChatMessage>> = repository.observeChatMessages(roomId)
        .map { list ->
            val newest = list.lastOrNull()
            if (!chatInitialized) {
                chatInitialized = true
                lastShownMessageId = newest?.id
            } else if (newest != null && newest.id.isNotBlank() && newest.id != lastShownMessageId) {
                lastShownMessageId = newest.id
                showTransientChatBubble(newest)
            }
            list
        }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing chat messages in $roomId", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val roomState: StateFlow<UiState<OnlineRoom?>> = repository.observeRoom(roomId)
        .map<OnlineRoom?, UiState<OnlineRoom?>> { room ->
            if (room != null && room.status == "finished") {
                if (!statsRecorded) {
                    statsRecorded = true
                    val won = room.winnerUid == currentUserId
                    viewModelScope.launch {
                        repository.recordMatchStats(currentUserId, won, 0)
                    }
                }
                if (voiceManager.state.value.isActive) {
                    leaveVoiceChat()
                }
            }
            UiState.Success(room)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing room $roomId", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Connection error in room"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private fun showTransientChatBubble(message: RoomChatMessage) {
        chatBubbleJob?.cancel()
        _latestToastChat.value = message
        chatBubbleJob = viewModelScope.launch {
            delay(3600)
            if (_latestToastChat.value?.id == message.id) {
                _latestToastChat.value = null
            }
        }
    }

    fun dismissToastChat() {
        chatBubbleJob?.cancel()
        _latestToastChat.value = null
    }

    fun clearError() {
        _actionError.value = null
    }

    fun startRoom(room: OnlineRoom) {
        viewModelScope.launch {
            _actionError.value = null
            repository.startRoom(room).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to start match"
            }
        }
    }

    fun leaveWaitingRoom(onLeft: () -> Unit) {
        viewModelScope.launch {
            leaveVoiceChatInternal()
            repository.leaveWaitingRoom(roomId)
            onLeft()
        }
    }

    fun joinVoiceChat(room: OnlineRoom) {
        if (room.status == "finished") return
        if (voiceManager.state.value.isActive) return

        voiceSessionNonce += 1L
        val currentSession = voiceSessionNonce
        val speaker = voiceManager.state.value.isSpeakerOn
        voiceManager.start(
            uid = currentUserId,
            sessionNonce = currentSession,
            initialMuted = false,
            initialSpeakerOn = speaker
        )

        val playerIndex = room.memberUids.indexOf(currentUserId)
        val playerName = room.playerNames.getOrElse(playerIndex) { currentUserName }
            .ifBlank { currentUserName }

        viewModelScope.launch {
            repository.upsertVoicePeer(
                roomId = roomId,
                displayName = playerName,
                micMuted = false,
                voiceJoined = true,
                sessionNonce = currentSession
            ).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to join voice channel"
            }
        }

        peerSyncJob?.cancel()
        peerSyncJob = viewModelScope.launch {
            voicePeers.collect { peers ->
                if (voiceManager.state.value.isActive) {
                    voiceManager.syncPeers(peers)
                }
            }
        }

        signalCollectJob?.cancel()
        signalCollectJob = viewModelScope.launch {
            repository.observeIncomingVoiceSignals(roomId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing voice signals", error)
                }
                .collect { signals ->
                    signals.forEach { signal ->
                        val sigId = signal.id
                        if (sigId.isNotBlank() && processedSignalIds.add(sigId)) {
                            if (processedSignalIds.size > 200) {
                                val first = processedSignalIds.firstOrNull()
                                if (first != null) processedSignalIds.remove(first)
                            }
                            voiceManager.handleIncomingSignal(signal)
                            launch {
                                repository.deleteVoiceSignal(roomId, sigId)
                            }
                        }
                    }
                }
        }
    }

    fun leaveVoiceChat() {
        viewModelScope.launch {
            leaveVoiceChatInternal()
        }
    }

    private suspend fun leaveVoiceChatInternal() {
        signalCollectJob?.cancel()
        signalCollectJob = null
        peerSyncJob?.cancel()
        peerSyncJob = null
        voiceManager.stop()
        kotlinx.coroutines.withContext(NonCancellable) {
            repository.removeVoicePeer(roomId)
        }
    }

    fun toggleMicMute(room: OnlineRoom?) {
        val currentlyMuted = voiceManager.state.value.isMuted
        val nextMuted = !currentlyMuted
        voiceManager.setMuted(nextMuted)
        if (room != null && room.status != "finished" && voiceManager.state.value.isActive) {
            val playerIndex = room.memberUids.indexOf(currentUserId)
            val playerName = room.playerNames.getOrElse(playerIndex) { currentUserName }
                .ifBlank { currentUserName }
            viewModelScope.launch {
                repository.upsertVoicePeer(
                    roomId = roomId,
                    displayName = playerName,
                    micMuted = nextMuted,
                    voiceJoined = true,
                    sessionNonce = voiceSessionNonce
                )
            }
        }
    }

    fun toggleSpeakerphone() {
        val nextSpeaker = !voiceManager.state.value.isSpeakerOn
        voiceManager.setSpeakerphone(nextSpeaker)
    }

    fun sendChatMessage(room: OnlineRoom, text: String, isQuickReaction: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val playerIndex = room.memberUids.indexOf(currentUserId)
        val playerName = room.playerNames.getOrElse(playerIndex) { currentUserName }
            .ifBlank { currentUserName }
        val playerColor = LudoColor.fromNameOrNull(
            room.playerColors.getOrElse(playerIndex) { "BLUE" }
        ) ?: LudoColor.BLUE

        viewModelScope.launch {
            repository.sendChatMessage(
                roomId = roomId,
                senderName = playerName,
                senderColor = playerColor,
                rawText = trimmed,
                isQuickReaction = isQuickReaction
            ).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun rollDice(room: OnlineRoom) {
        if (_isDiceRolling.value || room.status != "playing") return
        val domainState = room.toLudoGameState()
        if (domainState.turnPhase != TurnPhase.ROLL) return
        if (domainState.activePlayer.uid != currentUserId) return

        viewModelScope.launch {
            _isDiceRolling.value = true
            _actionError.value = null
            delay(360)
            val rolled = Random.nextInt(1, 7)
            val nextState = LudoEngine.applyRoll(domainState, rolled)
            _isDiceRolling.value = false

            repository.submitTurnState(room, nextState).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to sync dice roll"
            }
        }
    }

    fun selectToken(room: OnlineRoom, tokenIndex: Int) {
        if (_isDiceRolling.value || room.status != "playing") return
        val domainState = room.toLudoGameState()
        if (domainState.turnPhase != TurnPhase.MOVE) return
        if (domainState.activePlayer.uid != currentUserId) return

        val legalIndices = LudoEngine.getLegalMoves(domainState, domainState.diceValue)
            .map { it.tokenIndex }
        if (tokenIndex !in legalIndices) return

        val nextState = LudoEngine.applyMove(domainState, tokenIndex)
        viewModelScope.launch {
            _actionError.value = null
            repository.submitTurnState(room, nextState).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to sync move"
            }
        }
    }

    override fun onCleared() {
        signalCollectJob?.cancel()
        peerSyncJob?.cancel()
        voiceManager.release()
        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            repository.removeVoicePeer(roomId)
        }
        super.onCleared()
    }

    private companion object {
        const val TAG = "OnlineGameVM"
    }
}
