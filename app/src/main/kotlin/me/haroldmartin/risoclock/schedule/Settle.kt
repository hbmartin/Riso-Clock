package me.haroldmartin.risoclock.schedule

import me.haroldmartin.risoclock.schedule.RingState.Ringing
import me.haroldmartin.risoclock.schedule.RingState.Snoozed
import java.time.Duration
import java.time.Instant

// A smaller step back is the network correcting the clock, not a new time.
private val clockCorrection = Duration.ofMinutes(1)
private const val MISSED_KEPT = 5

/**
 * Brings everything up to [now]: starts what is due, ends what has rung long enough and notes what was missed. Doing
 * it twice changes nothing, so it runs before and after every change, and whenever the device starts or its clock or
 * time zone changes.
 */
internal fun Schedule.settled(now: Moment): Schedule =
    copy(timers = timers.map { it.settled(now) }, stopwatch = stopwatch.settled(now))
        .withRingsSettled(now)
        .withDueAlarms(now)

private val Timer.deadline: Stamp?
    get() = when (state) {
        is TimerState.Running -> state.end
        is TimerState.Ringing -> state.end
        is TimerState.Paused, is TimerState.Unanswered -> null
    }

private val Ring.deadline: Stamp
    get() = when (state) {
        is Ringing -> state.since
        is Snoozed -> state.until
    }

// Leave earlier boots' stamps in storage. Do not announce them or schedule wake-ups against an unset clock.
internal fun Schedule.available(now: Moment): Schedule = if (now.isClockSet) {
    this
} else {
    copy(
        timers = timers.filter { it.deadline?.isUsable(now) != false },
        rings = rings.filter { it.deadline.isUsable(now) },
    )
}

// Keep a working wall time for recovery even if the clock is lost before a reboot. Wake-ups still use
// the current clock and elapsed time to schedule the remaining delay.
private fun Stamp.recovered(now: Moment): Stamp? = when {
    !isUsable(now) -> null
    !now.isClockSet -> this
    else -> rebased(now)
}

private fun Timer.settled(now: Moment): Timer {
    val saved = deadline ?: return this
    // Wait for the current clock. A deadline saved without a clock on a previous boot can never be recovered.
    val end = saved.recovered(now)
    return when {
        end == null && !now.isClockSet -> this
        end == null -> copy(state = TimerState.Unanswered(saved.wall))
        !end.hasPassed(now) -> copy(state = TimerState.Running(end))
        -end.millisFrom(now) < now.silence.toMillis() -> copy(state = TimerState.Ringing(end))
        else -> copy(state = TimerState.Unanswered(end.wall))
    }
}

private fun Schedule.withRingsSettled(now: Moment): Schedule {
    val current = rings.map { it.settled(now) }
    val (silenced, active) = current.partition { it.hasRungOut(now) }
    return copy(rings = active).unanswered(silenced)
}

private fun Ring.settled(now: Moment): Ring {
    val stamp = deadline.recovered(now) ?: return this
    val next = if (state is Snoozed && !stamp.hasPassed(now)) Snoozed(stamp) else Ringing(stamp)
    return copy(state = next)
}

private fun Ring.hasRungOut(now: Moment): Boolean = when {
    !deadline.isUsable(now) -> now.isClockSet
    state is Ringing -> -state.since.millisFrom(now) >= now.silence.toMillis()
    else -> false
}

// A one-time alarm is over once it has been stopped or missed.
private fun Schedule.unanswered(over: List<Ring>): Schedule {
    val notes = over.mapNotNull { ring ->
        alarms.find { it.id == ring.alarmId }
            ?.let { alarm -> Missed(alarmId = alarm.id, due = ring.due, label = alarm.label) }
    }
    return copy(missed = (missed + notes).distinct().takeLast(MISSED_KEPT)).withFinished(over)
}

private fun Schedule.withDueAlarms(now: Moment): Schedule {
    if (!now.isClockSet) return this
    val known = copy(alarms = alarms.map { it.withPlausibleHistory(now) })
    val rung = known.alarms.filter(Alarm::isEnabled).fold(known) { schedule, alarm ->
        val due = alarm.lastDue(now)
        if (due == null) schedule else schedule.ringing(alarm = alarm, due = due, now = now)
    }
    return rung.copy(alarms = rung.alarms.map { it.withPastSkipDropped(now) })
}

// After the user turns the clock back, its alarms are ahead again.
private fun Alarm.withPlausibleHistory(now: Moment): Alarm {
    val isAhead = Instant.ofEpochMilli(handled) > now.wall + clockCorrection
    return if (isAhead) copy(handled = now.wall.toEpochMilli()) else this
}

private fun Schedule.ringing(alarm: Alarm, due: Occurrence, now: Moment): Schedule {
    val lateBy = Duration.between(due.instant, now.wall)
    val stillSkipped = alarm.skipped?.takeIf { it > due.day.toEpochDay() }
    val answered = alarm.copy(handled = due.instant.toEpochMilli(), skipped = stillSkipped)
    val ring = Ring(
        alarmId = alarm.id,
        due = due.instant.toEpochMilli(),
        state = Ringing(now.stamp(-lateBy.toMillis())),
    )
    val others = rings.filter { it.alarmId != alarm.id }
    val noted = copy(alarms = alarms.map { if (it.id == alarm.id) answered else it }, rings = others)
    val isLate = lateBy >= now.silence
    return if (isLate) noted.unanswered(listOf(ring)) else noted.copy(rings = others + ring)
}
