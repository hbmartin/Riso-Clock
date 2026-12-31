package me.haroldmartin.risoclock.schedule

import me.haroldmartin.risoclock.schedule.RingState.Ringing
import me.haroldmartin.risoclock.schedule.RingState.Snoozed

private const val MILLIS_PER_MINUTE = 60_000L

/** Adds an alarm, or replaces the one with its id, and switches it on. */
internal fun Schedule.withAlarm(alarm: Alarm, now: Moment): Schedule {
    val isNew = alarms.all { it.id != alarm.id }
    val id = if (isNew) lastId + 1 else alarm.id
    val saved = alarm.copy(id = id, isEnabled = true, skipped = null, handled = now.wall.toEpochMilli())
        .withUpcomingDate(now)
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
        val skipped = alarm.skipped
        val restored = withAlarm(alarm = alarm, now = now)
        restored.copy(alarms = restored.alarms.map { if (it.id == alarm.id) it.copy(skipped = skipped) else it })
    } else {
        copy(alarms = alarms.filter { it.id != alarm.id } + alarm)
    }

internal fun Schedule.withSwitched(id: Int, isEnabled: Boolean, now: Moment): Schedule {
    val alarm = alarms.find { it.id == id }
    return when {
        alarm == null -> this
        isEnabled -> withAlarm(alarm = alarm, now = now)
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
            isSkipping -> alarm.copy(skipped = next?.toLocalDate()?.toEpochDay())
            else -> alarm.copy(skipped = null)
        }
    },
)

internal val Schedule.ringing: List<Ring> get() = rings.filter { it.state is Ringing }

/** Snoozes everything that rings now for the shortest snooze among it, so that it comes back together. */
internal fun Schedule.withSnooze(now: Moment): Schedule {
    val ids = ringing.map(Ring::alarmId)
    val minutes = alarms.filter { it.id in ids }.minOfOrNull(Alarm::snoozeMinutes) ?: DEFAULT_SNOOZE
    val until = now.stamp(millisFromNow = minutes * MILLIS_PER_MINUTE)
    return copy(rings = rings.map { if (it.state is Ringing) it.copy(state = Snoozed(until)) else it })
}

/** Ends everything that rings now. */
internal fun Schedule.withRingingStopped(): Schedule =
    copy(rings = rings.filter { it.state !is Ringing }).withFinished(ringing)

/** Switches off the one-time alarms among the rings that are [over]. */
internal fun Schedule.withFinished(over: List<Ring>): Schedule {
    val ids = over.map(Ring::alarmId)
    return copy(
        alarms = alarms.map { if (it.id in ids && it.weekdays.isEmpty()) it.copy(isEnabled = false) else it },
    )
}

/** Ends one alarm's snooze for good. */
internal fun Schedule.withSnoozeEnded(alarmId: Int): Schedule =
    copy(rings = rings.filter { it.alarmId != alarmId }).withFinished(rings.filter { it.alarmId == alarmId })

internal fun Schedule.withMissedRead(): Schedule = copy(missed = emptyList())
