package me.haroldmartin.risoclock.ring

import android.content.ContentResolver
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import androidx.annotation.RawRes
import androidx.core.net.toUri
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.schedule.Sound
import me.haroldmartin.risoclock.settings.Settings

/** How the device makes itself heard. */
internal data class Voice(
    val sound: Sound,
    @RawRes val bundled: Int,
    val isVibrating: Boolean = false,
    val fadeSeconds: Int = 0,
)

/** One voice for all that rings: an alarm's if there is one, since it matters more than a timer. */
internal fun RingingNow.voice(settings: Settings): Voice? {
    val alarm = alarms.find { it.sound != Sound.Silent } ?: alarms.firstOrNull()
    return when {
        alarm != null -> Voice(
            sound = alarm.sound,
            bundled = R.raw.fallback_alarm,
            isVibrating = alarms.any { it.isVibrating },
            fadeSeconds = alarm.fadeSeconds,
        )

        timers.isNotEmpty() -> Voice(sound = settings.timerSound, bundled = R.raw.timer_done)

        else -> null
    }
}

/** Where to find the sound, best first. The app's own sound always plays when the others can't. */
internal fun Voice.sources(context: Context): List<Uri> {
    val own = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$bundled".toUri()
    return when (sound) {
        Sound.Silent -> emptyList()
        Sound.Bundled -> listOf(own)
        Sound.Default -> listOfNotNull(defaultAlarm(context), own)
        is Sound.Custom -> listOf(sound.uri.toUri(), own)
    }
}

private fun defaultAlarm(context: Context): Uri? =
    RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
