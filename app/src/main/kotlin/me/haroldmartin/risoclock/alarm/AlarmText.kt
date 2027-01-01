package me.haroldmartin.risoclock.alarm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.shortDay
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Sound
import me.haroldmartin.risoclock.schedule.zoneOr
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val DAYS_PER_WEEK = 7
private const val SECONDS_PER_MINUTE = 60
private val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
private val everyDay = DayOfWeek.entries.toSet()

/** A moment good enough to work out dates with. It says nothing about the time since the device started. */
internal fun ZonedDateTime.toMoment() = Moment(wall = toInstant(), elapsed = 0, boot = 0, zone = zone)

/** The days of the week in the order of the user's calendar. */
internal fun weekOf(locale: Locale): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return List(DAYS_PER_WEEK) { first.plus(it.toLong()) }
}

internal fun DayOfWeek.short(locale: Locale): String = getDisplayName(TextStyle.SHORT_STANDALONE, locale)

/** "Today", "Tomorrow" or "Fri 1 Jan". */
@Composable
@ReadOnlyComposable
internal fun dayName(day: LocalDate, now: ZonedDateTime, text: TimeText): String = when (day) {
    now.toLocalDate() -> stringResource(R.string.today)
    now.toLocalDate().plusDays(1) -> stringResource(R.string.tomorrow)
    else -> text.shortDay(day)
}

/** The days an alarm rings on. */
@Composable
@ReadOnlyComposable
internal fun Alarm.days(now: ZonedDateTime, text: TimeText): String = when (weekdays) {
    emptySet<DayOfWeek>() -> date?.takeIf { isEnabled }
        ?.let { dayName(day = LocalDate.ofEpochDay(it), now = now.withZoneSameInstant(zoneOr(now.zone)), text = text) }
        ?: stringResource(R.string.once)

    everyDay -> stringResource(R.string.every_day)

    weekend -> stringResource(R.string.weekends)

    everyDay - weekend -> stringResource(R.string.weekdays)

    else -> weekOf(text.locale).filter { it in weekdays }.joinToString(" ") { it.short(text.locale) }
}

@Composable
@ReadOnlyComposable
internal fun Sound.title(): String = when (this) {
    Sound.Default -> stringResource(R.string.sound_default)
    Sound.Silent -> stringResource(R.string.sound_silent)
    Sound.Bundled -> stringResource(R.string.sound_bundled)
    is Sound.Custom -> name
}

@Composable
@ReadOnlyComposable
internal fun fadeText(seconds: Int): String = when {
    seconds == 0 -> stringResource(R.string.off)
    seconds < SECONDS_PER_MINUTE -> stringResource(R.string.length_seconds, seconds)
    else -> stringResource(R.string.length_minutes, seconds / SECONDS_PER_MINUTE)
}
