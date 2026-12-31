package me.haroldmartin.risoclock.schedule

import me.haroldmartin.risoclock.schedule.RingState.Snoozed

// Elapsed time survives clock corrections. A returning snooze or restarted timer gets a new start.
internal val Ring.target: String?
    get() = (state as? RingState.Ringing)?.run { "alarm/$alarmId/$due/${since.target}" }

internal val Timer.target: String?
    get() = (state as? TimerState.Ringing)?.run { "timer/$id/${end.target}" }

/** Snooze just the alarms that the user answered, for the shortest of their snooze lengths. */
internal fun Schedule.withSnooze(now: Moment, targets: Set<String>): Schedule {
    val ids = rings.filter { it.target in targets }.map(Ring::alarmId)
    val minutes = alarms.filter { it.id in ids }.minOfOrNull(Alarm::snoozeMinutes) ?: return this
    val until = now.stamp(millisFromNow = minutes * MILLIS_PER_MINUTE)
    return copy(rings = rings.map { if (it.alarmId in ids) it.copy(state = Snoozed(until)) else it })
}

internal fun Schedule.withStopped(targets: Set<String>): Schedule {
    val (over, kept) = rings.partition { it.target in targets }
    val remaining = timers.map { timer ->
        if (timer.target in targets) timer.copy(state = TimerState.Paused(timer.length)) else timer
    }
    return copy(rings = kept, timers = remaining).withFinished(over)
}

private const val MILLIS_PER_MINUTE = 60_000L
