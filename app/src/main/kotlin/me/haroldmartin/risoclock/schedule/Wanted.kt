@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.schedule

/**
 * What the device should be doing. It is worked out from the saved state alone, never from what just happened, so
 * asking for it again is harmless and a restart loses nothing.
 */
internal data class Wanted(
    /** Wall-clock milliseconds of the next alarm, the end of the next snooze or the next timer's end. */
    val ringAt: Long?,
    /** Milliseconds since start of the moment something has rung long enough. */
    val quietAt: Long?,
    val ringing: RingingNow,
    val notices: List<Notice>,
)

internal data class RingingNow(
    val alarms: List<Alarm> = emptyList(),
    val timers: List<Timer> = emptyList(),
    val targets: Set<String> = emptySet(),
) {
    val isQuiet: Boolean get() = alarms.isEmpty() && timers.isEmpty()
    val isTimer: Boolean get() = alarms.isEmpty() && timers.isNotEmpty()
}

/** A notification that stays while its reason does. */
internal sealed interface Notice {
    val key: Int

    data class Snoozed(override val key: Int, val label: String, val until: Stamp) : Notice

    data class MissedAlarm(override val key: Int, val label: String, val due: Long) : Notice

    data class RunningTimer(override val key: Int, val label: String, val end: Long) : Notice

    data class UnansweredTimer(override val key: Int, val label: String, val end: Long) : Notice
}

internal val Ring.snoozedUntil: Stamp?
    get() = when (state) {
        is RingState.Snoozed -> state.until
        is RingState.Ringing -> null
    }

private val Ring.ringingSince: Stamp?
    get() = when (state) {
        is RingState.Snoozed -> null
        is RingState.Ringing -> state.since
    }

internal val Schedule.ringingNow: RingingNow get() = ringingAt(Long.MAX_VALUE)

/** During startup, exclude rings that began after the user pressed a side button. */
internal fun Schedule.ringingAt(elapsed: Long): RingingNow {
    val active = rings.filter { it.state is RingState.Ringing && it.state.since.elapsed <= elapsed }
    val ids = active.map(Ring::alarmId)
    val ended = timers.filter { it.state is TimerState.Ringing && it.state.end.elapsed <= elapsed }
    return RingingNow(
        alarms = alarms.filter { it.id in ids },
        timers = ended,
        targets = (active.mapNotNull { it.target } + ended.mapNotNull { it.target }).toSet(),
    )
}

internal val Schedule.isRinging: Boolean get() = !ringingNow.isQuiet

/** The next time an alarm goes off, a snooze included. */
internal fun Schedule.nextAlarmAt(now: Moment): Long? {
    val snoozes = rings.asSequence()
        .mapNotNull(Ring::snoozedUntil)
        .filter { it.isUsable(now) }
        .map { it.rebased(now).wall }
    if (!now.isClockSet) return snoozes.minOrNull()
    return (alarms.mapNotNull { it.next(now)?.run { instant.toEpochMilli() } } + snoozes).minOrNull()
}

internal fun Schedule.wanted(now: Moment): Wanted {
    val available = available(now)
    val silence = now.silence.toMillis()
    val states = available.timers.map(Timer::state)
    val timerEnds = states.filterIsInstance<TimerState.Running>().map { it.end.rebased(now).wall }
    val timersOver = states.filterIsInstance<TimerState.Ringing>().map { it.end }
    val ringingSince = available.rings.mapNotNull(Ring::ringingSince) + timersOver
    return Wanted(
        ringAt = (timerEnds + listOfNotNull(nextAlarmAt(now))).minOrNull(),
        quietAt = ringingSince.minOfOrNull { it.elapsed + silence },
        ringing = available.ringingNow,
        notices = available.notices(),
    )
}

private fun Schedule.notices(): List<Notice> {
    val snoozed = rings.mapNotNull { ring ->
        val label = alarms.find { it.id == ring.alarmId }?.label.orEmpty()
        ring.snoozedUntil?.let { Notice.Snoozed(key = ring.alarmId, label = label, until = it) }
    }
    val timed = timers.mapNotNull { timer ->
        when (timer.state) {
            is TimerState.Running -> Notice.RunningTimer(timer.id, timer.label, timer.state.end.wall)
            is TimerState.Unanswered -> Notice.UnansweredTimer(timer.id, timer.label, timer.state.end)
            is TimerState.Paused, is TimerState.Ringing -> null
        }
    }
    return snoozed + missed.map { Notice.MissedAlarm(key = it.alarmId, label = it.label, due = it.due) } + timed
}
