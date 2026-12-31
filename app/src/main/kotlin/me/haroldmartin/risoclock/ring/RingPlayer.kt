package me.haroldmartin.risoclock.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.getSystemService
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.pow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val PREPARE_LIMIT = 3_000L
private const val STEP = 1_000L
private const val STEPS_PER_SECOND = STEP / 1_000f
private const val QUIETEST = 0.02f
private const val TAG = "RisoClock"

// Half a second on, half a second off, repeated from the start.
private val pulse = longArrayOf(0, 500, 500)

private val attributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/** Sounds and vibrates until the coroutine that calls it is cancelled. Call it on the main thread. */
internal suspend fun Context.play(voice: Voice) {
    val vibrator = getSystemService<Vibrator>()
    val audio = getSystemService<AudioManager>()
    val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes).build()
    try {
        if (voice.isVibrating) vibrator?.pulse()
        // An alarm plays whether or not other apps give way.
        audio?.requestAudioFocus(focus)
        voice.sources(this).forEach { source -> playUntilItFails(source = source, fadeSeconds = voice.fadeSeconds) }
        awaitCancellation()
    } finally {
        vibrator?.cancel()
        audio?.abandonAudioFocusRequest(focus)
    }
}

// The usage tells the system to vibrate in silent mode and while the app isn't in front.
private fun Vibrator.pulse() {
    val effect = VibrationEffect.createWaveform(pulse, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
    } else {
        @Suppress("DEPRECATION")
        vibrate(effect, attributes)
    }
}

// Returns only when this source can't be played, so that the next one gets its turn.
private suspend fun Context.playUntilItFails(source: Uri, fadeSeconds: Int) {
    val player = MediaPlayer()
    try {
        player.setAudioAttributes(attributes)
        player.setDataSource(this, source)
        player.isLooping = true
        val isReady = withTimeoutOrNull(PREPARE_LIMIT) { player.prepared() } == true
        if (isReady) {
            player.setLoudness(if (fadeSeconds > 0) QUIETEST else 1f)
            player.start()
            player.keepGoing(fadeSeconds)
        }
    } catch (stop: CancellationException) {
        throw stop
    } catch (error: IOException) {
        Log.w(TAG, "This sound can't be opened", error)
    } catch (error: SecurityException) {
        Log.w(TAG, "This sound may not be opened", error)
    } catch (error: IllegalStateException) {
        Log.w(TAG, "This sound stopped", error)
    } finally {
        player.release()
    }
}

private suspend fun MediaPlayer.prepared(): Boolean = suspendCancellableCoroutine { waiting ->
    setOnPreparedListener { if (waiting.isActive) waiting.resume(true) }
    setOnErrorListener { _, _, _ ->
        if (waiting.isActive) waiting.resume(false)
        true
    }
    prepareAsync()
}

// Raises the volume step by step and watches that the sound is still there. The volume is the player's own, so the
// device's alarm volume stays as the user set it.
private suspend fun MediaPlayer.keepGoing(fadeSeconds: Int) {
    val steps = generateSequence(1) { it + 1 }
    for (step in steps) {
        delay(STEP)
        if (!isPlaying) break
        val share = step * STEPS_PER_SECOND / fadeSeconds.coerceAtLeast(1)
        if (share <= 1f) setLoudness(QUIETEST.pow(1 - share))
    }
}

private fun MediaPlayer.setLoudness(volume: Float) = setVolume(volume, volume)
