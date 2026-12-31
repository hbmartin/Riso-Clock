package me.haroldmartin.risoclock.look

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

/** Writes times and dates the way the user's language and device settings do. */
internal data class TimeText(val locale: Locale, val is24Hour: Boolean)

private fun TimeText.format(skeleton: String, time: TemporalAccessor): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(time)

/** Hours and minutes alone, for large digits. */
internal fun TimeText.digits(time: TemporalAccessor): String =
    DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale).format(time)

/** "AM" or "PM" to set beside large digits, or null on a 24-hour clock. */
internal fun TimeText.half(time: TemporalAccessor): String? =
    if (is24Hour) null else DateTimeFormatter.ofPattern("a", locale).format(time)

/** "14:32" or "2:32 PM" as part of a text. */
internal fun TimeText.time(time: TemporalAccessor): String = format(
    skeleton = if (is24Hour) "Hm" else "hma",
    time = time,
)

internal fun TimeText.time(millis: Long, zone: ZoneId): String = time(Instant.ofEpochMilli(millis).atZone(zone))

/** "Thursday 31 December". */
internal fun TimeText.day(time: TemporalAccessor): String = format(skeleton = "EEEEdMMMM", time = time)

/** "Thu 31 Dec". */
internal fun TimeText.shortDay(time: TemporalAccessor): String = format(skeleton = "EEEdMMM", time = time)

internal fun TimeText.weekday(time: TemporalAccessor): String = format(skeleton = "EEEE", time = time)

@Composable
internal fun rememberTimeText(): TimeText {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(context)
    return remember(locale, is24Hour) { TimeText(locale = locale, is24Hour = is24Hour) }
}
