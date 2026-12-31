package me.haroldmartin.risoclock.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private const val MINUTES_PER_HOUR = 60

// A week to find a weekday, a week more in case that one is skipped, and a day for the date line.
private const val DAYS_AHEAD = 16

internal val Alarm.time: LocalTime
    get() = LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR)

internal fun Alarm.zoneOr(device: ZoneId): ZoneId = city?.let { ZoneId.of(it.zone) } ?: device

/**
 * The first time the alarm is set for after [after], or null when it has none left. When the clocks skip its time, it
 * moves by as much as they do. When they repeat it, the first one counts.
 */
internal fun Alarm.nextAfter(after: Instant, device: ZoneId): ZonedDateTime? {
    val zone = zoneOr(device)
    val today = after.atZone(zone).toLocalDate()
    val days = if (weekdays.isEmpty()) {
        listOfNotNull(date?.let(LocalDate::ofEpochDay))
    } else {
        // Start a day early: a time that the clocks moved over midnight belongs to the day before.
        (-1L..DAYS_AHEAD).map(today::plusDays).filter { it.dayOfWeek in weekdays && it.toEpochDay() != skipped }
    }
    return days.map { day -> timeOn(day = day, zone = zone) }.firstOrNull { it.toInstant() > after }
}

private fun Alarm.timeOn(day: LocalDate, zone: ZoneId) = ZonedDateTime.of(day, time, zone).withEarlierOffsetAtOverlap()

/** The alarm without a skipped day whose time is over. It counts as dealt with, so that it can't ring any more. */
internal fun Alarm.withPastSkipDropped(now: Moment): Alarm {
    val time = skipped?.let { timeOn(day = LocalDate.ofEpochDay(it), zone = zoneOr(now.zone)).toInstant() }
    val isOver = time != null && time <= now.wall
    return if (isOver) copy(skipped = null, handled = maxOf(handled, time.toEpochMilli())) else this
}

/** The next time this alarm rings if it is on. */
internal fun Alarm.next(now: Moment): ZonedDateTime? =
    if (isEnabled) nextAfter(after = maxOf(now.wall, Instant.ofEpochMilli(handled)), device = now.zone) else null

/** The latest time the alarm was due and not dealt with, or null when nothing is due. */
internal fun Alarm.lastDue(now: Moment): Instant? =
    generateSequence(nextAfter(after = Instant.ofEpochMilli(handled), device = now.zone)) { due ->
        nextAfter(after = due.toInstant(), device = now.zone)
    }.map(ZonedDateTime::toInstant).takeWhile { it <= now.wall }.lastOrNull()

/** The day a one-time alarm gets when the user picks none, or picked one whose time is over. */
internal fun Alarm.withUpcomingDate(now: Moment): Alarm {
    if (weekdays.isNotEmpty()) return copy(date = null)
    val zone = zoneOr(now.zone)
    val isStillAhead = date != null && nextAfter(after = now.wall, device = now.zone) != null
    val today = now.wall.atZone(zone).toLocalDate()
    val upcoming = listOf(today, today.plusDays(1)).firstOrNull { day ->
        timeOn(day = day, zone = zone).toInstant() > now.wall
    }
    return if (isStillAhead) this else copy(date = (upcoming ?: today.plusDays(2)).toEpochDay())
}
