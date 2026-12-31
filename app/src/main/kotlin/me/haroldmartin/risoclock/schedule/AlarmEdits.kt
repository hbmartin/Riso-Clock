package me.haroldmartin.risoclock.schedule

import me.haroldmartin.risoclock.schedule.RingState.Ringing
import java.time.LocalDate

/** Saving a draft only replaces the schedule if the user changed when the alarm should ring. */
internal fun Schedule.withAlarm(alarm: Alarm, now: Moment): Schedule {
    val live = alarms.find { it.id == alarm.id }
    if (live != null && live.sameScheduleAs(alarm)) {
        val updated = alarm.copy(isEnabled = live.isEnabled, handled = live.handled, skipped = live.skipped)
        return copy(alarms = alarms.map { if (it.id == alarm.id) updated else it })
    }
    val skip = live?.skipped?.takeIf { LocalDate.ofEpochDay(it).dayOfWeek in alarm.weekdays }
    return armed(alarm.copy(skipped = skip), now)
}

internal fun Alarm.sameScheduleAs(other: Alarm): Boolean =
    minuteOfDay == other.minuteOfDay && date == other.date &&
        weekdays == other.weekdays && city?.zone == other.city?.zone

private fun Schedule.armed(alarm: Alarm, now: Moment): Schedule {
    val id = if (alarm.id == 0) lastId + 1 else alarm.id
    val saved = alarm.copy(id = id, isEnabled = true, handled = now.wall.toEpochMilli()).withUpcomingDate(now)
    return copy(
        alarms = alarms.filter { it.id != id } + saved,
        rings = rings.filter { it.alarmId != id },
        lastId = maxOf(lastId, id),
    )
}

internal fun Schedule.withoutAlarm(id: Int): Schedule = copy(
    alarms = alarms.filter { it.id != id },
    rings = rings.filter { it.alarmId != id },
    missed = missed.filter { it.alarmId != id },
)

/** Puts back a deleted alarm as it was. What it should have done meanwhile is let go. */
internal fun Schedule.withRestored(alarm: Alarm, now: Moment): Schedule =
    if (alarm.isEnabled) {
        armed(alarm, now)
    } else {
        copy(alarms = alarms.filter { it.id != alarm.id } + alarm)
    }

internal fun Schedule.withSwitched(id: Int, isEnabled: Boolean, now: Moment): Schedule {
    val alarm = alarms.find { it.id == id }
    return when {
        alarm == null -> this
        isEnabled -> armed(alarm.copy(skipped = null), now)
        else -> copy(
            alarms = alarms.map { if (it.id == id) it.copy(isEnabled = false, skipped = null) else it },
            rings = rings.filter { it.alarmId != id },
        )
    }
}

/** Lets a repeating alarm sit out its next day, or takes that back. */
internal fun Schedule.withSkipped(id: Int, isSkipping: Boolean, now: Moment): Schedule = copy(
    alarms = alarms.map { alarm ->
        val next = alarm.copy(skipped = null).next(now)
        when {
            alarm.id != id || alarm.weekdays.isEmpty() -> alarm
            isSkipping -> alarm.copy(skipped = next?.run { day.toEpochDay() })
            else -> alarm.copy(skipped = null)
        }
    },
)

internal val Schedule.ringing: List<Ring> get() = rings.filter { it.state is Ringing }

/** Switches off the one-time alarms among the rings that are [over]. */
internal fun Schedule.withFinished(over: List<Ring>): Schedule {
    val ids = over.map(Ring::alarmId)
    return copy(
        alarms = alarms.map { if (it.id in ids && it.weekdays.isEmpty()) it.copy(isEnabled = false) else it },
    )
}

/** Ends one alarm's snooze for good. */
internal fun Schedule.withSnoozeEnded(alarmId: Int, until: String): Schedule {
    val (over, kept) = rings.partition { it.alarmId == alarmId && it.snoozedUntil?.target == until }
    return copy(rings = kept).withFinished(over)
}

internal fun Schedule.withMissedRead(alarmId: Int, due: Long): Schedule =
    copy(missed = missed.filterNot { it.alarmId == alarmId && it.due == due })
