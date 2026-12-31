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
internal fun Schedule.settled(now: Moment): Schedule = withTimersSettled(now).withRingsSettled(now).withDueAlarms(now)

private fun Schedule.withTimersSettled(now: Moment) = copy(timers = timers.map { it.settled(now) })

private fun Timer.settled(now: Moment): Timer {
    val end = when (state) {
        is TimerState.Running -> state.end
        is TimerState.Ringing -> state.end
        is TimerState.Paused, is TimerState.Unanswered -> null
    }?.rebased(now)
    return when {
        end == null -> this
        !end.hasPassed(now) -> copy(state = TimerState.Running(end))
        -end.millisFrom(now) < now.silence.toMillis() -> copy(state = TimerState.Ringing(end))
        else -> copy(state = TimerState.Unanswered(end.wall))
    }
}

private fun Schedule.withRingsSettled(now: Moment): Schedule {
    val current = rings.map { ring -> ring.settled(now) }
    val (silenced, active) = current.partition { it.hasRungOut(now) }
    return copy(rings = active).unanswered(silenced)
}

private fun Ring.settled(now: Moment): Ring = when (state) {
    is Ringing -> {
        copy(state = Ringing(state.since.rebased(now)))
    }

    is Snoozed -> {
        val until = state.until.rebased(now)
        copy(state = if (until.hasPassed(now)) Ringing(until) else Snoozed(until))
    }
}

private fun Ring.hasRungOut(now: Moment): Boolean =
    state is Ringing && -state.since.millisFrom(now) >= now.silence.toMillis()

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

private fun Schedule.ringing(alarm: Alarm, due: Instant, now: Moment): Schedule {
    val stillSkipped = alarm.skipped?.takeIf { it > alarm.dayOf(due, now) }
    val answered = alarm.copy(handled = due.toEpochMilli(), skipped = stillSkipped)
    val ring = Ring(alarmId = alarm.id, due = due.toEpochMilli(), state = Ringing(now.stamp()))
    val others = rings.filter { it.alarmId != alarm.id }
    val noted = copy(alarms = alarms.map { if (it.id == alarm.id) answered else it }, rings = others)
    val isLate = Duration.between(due, now.wall) >= now.silence
    return if (isLate) noted.unanswered(listOf(ring)) else noted.copy(rings = others + ring)
}

private fun Alarm.dayOf(due: Instant, now: Moment): Long = due.atZone(zoneOr(now.zone)).toLocalDate().toEpochDay()
