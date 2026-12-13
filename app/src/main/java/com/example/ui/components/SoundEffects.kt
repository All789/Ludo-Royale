package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class LudoSoundPlayer {

    private val sampleRate = 22050
    private val playLock = Any()

    private var diceTrack: AudioTrack? = null
    private var hopTrackA: AudioTrack? = null
    private var hopTrackB: AudioTrack? = null
    private var useHopA = true
    private var captureTrack: AudioTrack? = null
    private var homeGoalTrack: AudioTrack? = null
    private var winTrack: AudioTrack? = null

    init {
        try {
            diceTrack = buildStaticTrack(synthesizeDiceRattle())
            hopTrackA = buildStaticTrack(synthesizeHopTap())
            hopTrackB = buildStaticTrack(synthesizeHopTap())
            captureTrack = buildStaticTrack(synthesizeCaptureSwoosh())
            homeGoalTrack = buildStaticTrack(synthesizeHomeGoalChime())
            winTrack = buildStaticTrack(synthesizeVictoryFanfare())
        } catch (t: Throwable) {
            Log.w("LudoSound", "AudioTrack synthesis unavailable: ${t.message}")
        }
    }

    fun playDiceRoll(enabled: Boolean) {
        if (!enabled) return
        replayTrack(diceTrack)
    }

    fun playHop(enabled: Boolean) {
        if (!enabled) return
        val track = synchronized(playLock) {
            useHopA = !useHopA
            if (useHopA) hopTrackA else hopTrackB
        }
        replayTrack(track)
    }

    fun playCapture(enabled: Boolean) {
        if (!enabled) return
        replayTrack(captureTrack)
    }

    fun playHomeGoal(enabled: Boolean) {
        if (!enabled) return
        replayTrack(homeGoalTrack)
    }

    fun playWin(enabled: Boolean) {
        if (!enabled) return
        replayTrack(winTrack)
    }

    fun release() {
        synchronized(playLock) {
            listOf(diceTrack, hopTrackA, hopTrackB, captureTrack, homeGoalTrack, winTrack).forEach { track ->
                try {
                    track?.pause()
                    track?.flush()
                    track?.release()
                } catch (_: Throwable) { }
            }
            diceTrack = null
            hopTrackA = null
            hopTrackB = null
            captureTrack = null
            homeGoalTrack = null
            winTrack = null
        }
    }

    private fun replayTrack(track: AudioTrack?) {
        if (track == null) return
        synchronized(playLock) {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.setPlaybackHeadPosition(0)
                track.play()
            } catch (_: Throwable) { }
        }
    }

    private fun buildStaticTrack(samples: ShortArray): AudioTrack {
        val byteCount = samples.size * 2
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteCount)
            .build()
        track.write(samples, 0, samples.size)
        return track
    }

    /**
     * Gentle wooden board pawn hop tap (~40ms).
     */
    private fun synthesizeHopTap(): ShortArray {
        val total = (sampleRate * 0.042).toInt()
        val out = FloatArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / total
            val freq = 390.0 + 260.0 * progress
            phase += 2.0 * PI * freq / sampleRate
            val attack = (i / (sampleRate * 0.004)).coerceAtMost(1.0)
            val env = attack * exp(-t * 85.0)
            out[i] = (sin(phase) * 0.36 * env).toFloat()
        }
        return toPcm16(out)
    }

    /**
     * Tactile 4-click wooden dice rattle (~170ms).
     */
    private fun synthesizeDiceRattle(): ShortArray {
        val total = (sampleRate * 0.175).toInt()
        val out = FloatArray(total)
        val clickStartsMs = listOf(0, 42, 86, 130)
        val clickFreqs = listOf(280.0, 360.0, 310.0, 420.0)
        clickStartsMs.forEachIndexed { idx, startMs ->
            val startIdx = (sampleRate * (startMs / 1000.0)).toInt()
            val len = (sampleRate * 0.022).toInt()
            val freq = clickFreqs[idx]
            for (j in 0 until len) {
                val pos = startIdx + j
                if (pos >= total) break
                val t = j.toDouble() / sampleRate
                val env = exp(-t * 140.0)
                val tone = sin(2.0 * PI * freq * t) + 0.4 * sin(2.0 * PI * freq * 2.3 * t)
                out[pos] += (tone * 0.28 * env).toFloat()
            }
        }
        return toPcm16(out)
    }

    /**
     * Punchy capture chime (~220ms).
     */
    private fun synthesizeCaptureSwoosh(): ShortArray {
        val total = (sampleRate * 0.22).toInt()
        val out = FloatArray(total)
        addBellNote(out, startSec = 0.0, durSec = 0.12, freqHz = 659.25, gain = 0.38)
        addBellNote(out, startSec = 0.07, durSec = 0.15, freqHz = 987.77, gain = 0.42)
        return toPcm16(out)
    }

    /**
     * Sparkling ascending Royal Crystal Bell Arpeggio when any pawn reaches Home (C5-E5-G5-B5-C6).
     */
    private fun synthesizeHomeGoalChime(): ShortArray {
        val total = (sampleRate * 0.68).toInt()
        val out = FloatArray(total)
        val notes = listOf(523.25, 659.25, 783.99, 987.77, 1046.50)
        notes.forEachIndexed { idx, freq ->
            addBellNote(
                buffer = out,
                startSec = idx * 0.068,
                durSec = 0.34,
                freqHz = freq,
                gain = if (idx == notes.lastIndex) 0.40 else 0.28
            )
        }
        return toPcm16(out)
    }

    /**
     * Celebratory royal fanfare chord on match win (~880ms).
     */
    private fun synthesizeVictoryFanfare(): ShortArray {
        val total = (sampleRate * 0.88).toInt()
        val out = FloatArray(total)
        addBellNote(out, startSec = 0.0, durSec = 0.26, freqHz = 523.25, gain = 0.26)
        addBellNote(out, startSec = 0.09, durSec = 0.28, freqHz = 659.25, gain = 0.26)
        addBellNote(out, startSec = 0.18, durSec = 0.30, freqHz = 783.99, gain = 0.28)
        // Final sustained triumphant chord C5 + E5 + G5 + C6
        addBellNote(out, startSec = 0.30, durSec = 0.56, freqHz = 523.25, gain = 0.22)
        addBellNote(out, startSec = 0.30, durSec = 0.56, freqHz = 659.25, gain = 0.20)
        addBellNote(out, startSec = 0.30, durSec = 0.56, freqHz = 783.99, gain = 0.22)
        addBellNote(out, startSec = 0.30, durSec = 0.56, freqHz = 1046.50, gain = 0.32)
        return toPcm16(out)
    }

    private fun addBellNote(
        buffer: FloatArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        gain: Double
    ) {
        val startIdx = (sampleRate * startSec).toInt()
        val noteLen = (sampleRate * durSec).toInt()
        for (i in 0 until noteLen) {
            val pos = startIdx + i
            if (pos >= buffer.size) break
            val t = i.toDouble() / sampleRate
            val attack = (i / (sampleRate * 0.008)).coerceAtMost(1.0)
            val env = attack * exp(-t * 8.5)
            val fundamental = sin(2.0 * PI * freqHz * t)
            val harmonic2 = 0.30 * sin(2.0 * PI * freqHz * 2.0 * t) * exp(-t * 14.0)
            val harmonic3 = 0.10 * sin(2.0 * PI * freqHz * 3.0 * t) * exp(-t * 20.0)
            buffer[pos] += ((fundamental + harmonic2 + harmonic3) * gain * env).toFloat()
        }
    }

    private fun toPcm16(floats: FloatArray): ShortArray {
        return ShortArray(floats.size) { idx ->
            val clamped = floats[idx].coerceIn(-0.95f, 0.95f)
            (clamped * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
