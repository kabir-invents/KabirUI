package com.kabirinvents.kabirlauncher

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

internal enum class ActionCue(val millis: Int) { CLICK(46), ALL_SET(360) }

internal interface CueOutput {
    fun play(cue: ActionCue)
    fun stop()
}

internal const val ACTION_SOUNDS_KEY = "action_sounds"

internal class ActionSounds(
    initial: Boolean,
    private val persist: (Boolean) -> Unit,
    private val allowed: () -> Boolean,
    private val output: CueOutput
) {
    var enabled by mutableStateOf(initial)
        private set
    private var active = false

    fun change(value: Boolean) {
        if (enabled == value) return
        enabled = value
        persist(value)
        if (!value) output.stop()
    }

    fun foreground(value: Boolean) {
        active = value
        if (!value) output.stop()
    }

    fun play(cue: ActionCue) {
        if (enabled && active && allowed()) output.play(cue)
    }
}

internal fun soundPolicy(touchSounds: Boolean, ringer: Int, filter: Int, muted: Boolean): Boolean =
    touchSounds && ringer == AudioManager.RINGER_MODE_NORMAL &&
        filter == NotificationManager.INTERRUPTION_FILTER_ALL && !muted

internal fun Context.permitsActionSounds(): Boolean = runCatching {
    val audio = getSystemService(AudioManager::class.java) ?: return false
    val notifications = getSystemService(NotificationManager::class.java) ?: return false
    soundPolicy(
        Settings.System.getInt(contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0) == 1,
        audio.ringerMode, notifications.currentInterruptionFilter,
        audio.isStreamMute(AudioManager.STREAM_SYSTEM) || audio.getStreamVolume(AudioManager.STREAM_SYSTEM) == 0
    )
}.getOrDefault(false)

// Original mono cues. A short attack and release prevent discontinuities at either end.
internal const val CUE_RATE = 24000
internal fun cueSamples(cue: ActionCue): ShortArray {
    val size = CUE_RATE * cue.millis / 1000
    fun tone(t: Double, hz: Double, decay: Double): Double {
        if (t <= 0) return 0.0
        return (t / .003).coerceAtMost(1.0) * exp(-decay * t) * sin(2 * PI * hz * t)
    }
    return ShortArray(size) { i ->
        val t = i.toDouble() / CUE_RATE
        val signal = when (cue) {
            ActionCue.CLICK -> .16 * tone(t, 770.0, 104.0) + .055 * tone(t, 1440.0, 155.0)
            ActionCue.ALL_SET -> .105 * tone(t, 659.25, 12.0) + .11 * tone(t - .082, 987.77, 14.0)
        }
        val fade = ((size - 1 - i) / (.014 * CUE_RATE)).coerceAtMost(1.0)
        (signal * fade * Short.MAX_VALUE).toInt().toShort()
    }
}

/** One brief sonification at a time. No media session, volume changes or deferred starts. */
internal class AndroidCueOutput : CueOutput {
    private val handler = Handler(Looper.getMainLooper())
    private var current: AudioTrack? = null
    private val release = Runnable { stop() }

    override fun play(cue: ActionCue) {
        stop()
        try {
            val samples = cueSamples(cue)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(CUE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2).build()
            current = track
            if (track.write(samples, 0, samples.size) != samples.size) return stop()
            track.play()
            handler.postDelayed(release, cue.millis + 120L)
        } catch (_: RuntimeException) {
            // Feedback is optional even if the device cannot allocate an audio track.
            stop()
        }
    }

    override fun stop() {
        handler.removeCallbacks(release)
        current?.let { track ->
            runCatching { track.pause() }
            runCatching { track.release() }
        }
        current = null
    }
}
