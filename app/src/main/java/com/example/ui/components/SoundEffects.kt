package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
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

    fun playDiceRoll(enabled: Boolean, volume: Float = 1f) {
        if (!enabled || volume <= 0.005f) return
        replayTrack(diceTrack, volume)
    }

    fun playHop(enabled: Boolean, volume: Float = 1f) {
        if (!enabled || volume <= 0.005f) return
        val track = synchronized(playLock) {
            useHopA = !useHopA
            if (useHopA) hopTrackA else hopTrackB
        }
        replayTrack(track, volume)
    }

    fun playCapture(enabled: Boolean, volume: Float = 1f) {
        if (!enabled || volume <= 0.005f) return
        replayTrack(captureTrack, volume)
    }

    fun playHomeGoal(enabled: Boolean, volume: Float = 1f) {
        if (!enabled || volume <= 0.005f) return
        replayTrack(homeGoalTrack, volume)
    }

    fun playWin(enabled: Boolean, volume: Float = 1f) {
        if (!enabled || volume <= 0.005f) return
        replayTrack(winTrack, volume)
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

    private fun replayTrack(track: AudioTrack?, volume: Float) {
        if (track == null) return
        val v = volume.coerceIn(0f, 1f)
        val effectiveGain = (0.55f * v + 0.45f * v * v).coerceIn(0f, 1f)
        synchronized(playLock) {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.setPlaybackHeadPosition(0)
                track.setVolume(effectiveGain)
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
        track.setVolume(1.0f)
        return track
    }

    /**
     * Crisp, punchy wooden board pawn hop tap (~58ms).
     */
    private fun synthesizeHopTap(): ShortArray {
        val total = (sampleRate * 0.058).toInt()
        val out = FloatArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / total
            val freq = 420.0 + 300.0 * progress
            phase += 2.0 * PI * freq / sampleRate
            val attack = (i / (sampleRate * 0.003)).coerceAtMost(1.0)
            val env = attack * exp(-t * 54.0)
            val body = sin(phase) + 0.42 * sin(phase * 2.0) * exp(-t * 95.0)
            out[i] = (body * env).toFloat()
        }
        return toNormalizedPcm16(out, targetPeak = 0.94f)
    }

    /**
     * Tactile 5-click wooden dice cup rattle (~210ms).
     */
    private fun synthesizeDiceRattle(): ShortArray {
        val total = (sampleRate * 0.215).toInt()
        val out = FloatArray(total)
        val clickStartsMs = listOf(0, 38, 78, 122, 168)
        val clickFreqs = listOf(310.0, 410.0, 340.0, 470.0, 520.0)
        clickStartsMs.forEachIndexed { idx, startMs ->
            val startIdx = (sampleRate * (startMs / 1000.0)).toInt()
            val len = (sampleRate * 0.032).toInt()
            val freq = clickFreqs[idx]
            for (j in 0 until len) {
                val pos = startIdx + j
                if (pos >= total) break
                val t = j.toDouble() / sampleRate
                val env = exp(-t * 95.0)
                val tone = sin(2.0 * PI * freq * t) +
                    0.50 * sin(2.0 * PI * freq * 2.15 * t) +
                    0.22 * sin(2.0 * PI * freq * 3.4 * t)
                out[pos] += (tone * env).toFloat()
            }
        }
        return toNormalizedPcm16(out, targetPeak = 0.95f)
    }

    /**
     * Punchy capture chime (~250ms).
     */
    private fun synthesizeCaptureSwoosh(): ShortArray {
        val total = (sampleRate * 0.25).toInt()
        val out = FloatArray(total)
        addBellNote(out, startSec = 0.0, durSec = 0.14, freqHz = 659.25, gain = 0.85)
        addBellNote(out, startSec = 0.075, durSec = 0.17, freqHz = 987.77, gain = 0.95)
        return toNormalizedPcm16(out, targetPeak = 0.96f)
    }

    /**
     * Sparkling ascending Royal Crystal Bell Arpeggio when any pawn reaches Home (C5-E5-G5-B5-C6).
     */
    private fun synthesizeHomeGoalChime(): ShortArray {
        val total = (sampleRate * 0.72).toInt()
        val out = FloatArray(total)
        val notes = listOf(523.25, 659.25, 783.99, 987.77, 1046.50)
        notes.forEachIndexed { idx, freq ->
            addBellNote(
                buffer = out,
                startSec = idx * 0.068,
                durSec = 0.38,
                freqHz = freq,
                gain = if (idx == notes.lastIndex) 0.95 else 0.72
            )
        }
        return toNormalizedPcm16(out, targetPeak = 0.95f)
    }

    /**
     * Celebratory royal fanfare chord on match win (~920ms).
     */
    private fun synthesizeVictoryFanfare(): ShortArray {
        val total = (sampleRate * 0.92).toInt()
        val out = FloatArray(total)
        addBellNote(out, startSec = 0.0, durSec = 0.28, freqHz = 523.25, gain = 0.72)
        addBellNote(out, startSec = 0.09, durSec = 0.30, freqHz = 659.25, gain = 0.75)
        addBellNote(out, startSec = 0.18, durSec = 0.32, freqHz = 783.99, gain = 0.80)
        // Final sustained triumphant chord C5 + E5 + G5 + C6
        addBellNote(out, startSec = 0.30, durSec = 0.60, freqHz = 523.25, gain = 0.55)
        addBellNote(out, startSec = 0.30, durSec = 0.60, freqHz = 659.25, gain = 0.50)
        addBellNote(out, startSec = 0.30, durSec = 0.60, freqHz = 783.99, gain = 0.55)
        addBellNote(out, startSec = 0.30, durSec = 0.60, freqHz = 1046.50, gain = 0.82)
        return toNormalizedPcm16(out, targetPeak = 0.96f)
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
            val attack = (i / (sampleRate * 0.006)).coerceAtMost(1.0)
            val env = attack * exp(-t * 7.2)
            val fundamental = sin(2.0 * PI * freqHz * t)
            val harmonic2 = 0.34 * sin(2.0 * PI * freqHz * 2.0 * t) * exp(-t * 13.0)
            val harmonic3 = 0.14 * sin(2.0 * PI * freqHz * 3.0 * t) * exp(-t * 18.0)
            buffer[pos] += ((fundamental + harmonic2 + harmonic3) * gain * env).toFloat()
        }
    }

    private fun toNormalizedPcm16(floats: FloatArray, targetPeak: Float = 0.95f): ShortArray {
        var maxPeak = 0f
        for (sample in floats) {
            val a = abs(sample)
            if (a > maxPeak) maxPeak = a
        }
        val normScale = if (maxPeak > 0.0001f) targetPeak / maxPeak else 1f
        return ShortArray(floats.size) { idx ->
            val scaled = (floats[idx] * normScale).coerceIn(-0.98f, 0.98f)
            (scaled * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

@Composable
fun SoundVolumeControlCard(
    soundEnabled: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onPreviewSound: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderVolume by remember(volume) { mutableFloatStateOf(volume.coerceIn(0f, 1f)) }
    val displayPercent = if (soundEnabled) (sliderVolume * 100f).roundToInt() else 0
    val volumeIcon = when {
        !soundEnabled || sliderVolume <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
        sliderVolume < 0.55f -> Icons.AutoMirrored.Filled.VolumeDown
        else -> Icons.AutoMirrored.Filled.VolumeUp
    }

    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = volumeIcon,
                    contentDescription = stringResource(R.string.sound_volume_title),
                    tint = if (soundEnabled && sliderVolume > 0.01f) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sound_volume_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.sound_volume_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$displayPercent%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (soundEnabled) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Slider(
                    value = sliderVolume,
                    onValueChange = { next ->
                        sliderVolume = next.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        onVolumeChange(sliderVolume)
                        if (soundEnabled && sliderVolume > 0.01f) {
                            onPreviewSound(sliderVolume)
                        }
                    },
                    enabled = soundEnabled,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = GoldBright,
                        activeTrackColor = GoldPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        disabledThumbColor = Color.White.copy(alpha = 0.35f),
                        disabledActiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sound_volume_slider")
                )
                TextButton(
                    onClick = {
                        onVolumeChange(sliderVolume)
                        onPreviewSound(sliderVolume)
                    },
                    enabled = soundEnabled && sliderVolume > 0.01f,
                    modifier = Modifier.testTag("sound_preview_button")
                ) {
                    Text(
                        text = stringResource(R.string.sound_preview_button),
                        color = if (soundEnabled && sliderVolume > 0.01f) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
