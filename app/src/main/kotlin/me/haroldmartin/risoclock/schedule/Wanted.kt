@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.schedule

/**
 * What the device should be doing. It is worked out from the saved state alone, never from what just happened, so
 * asking for it again is harmless and a restart loses nothing.
 */
internal data class Wanted(
    /** Wall-clock milliseconds of the next alarm or the end of the next snooze. */
    val alarmAt: Long?,
    /** Milliseconds since start of the next timer's end, or of the moment something has rung long enough. */
    val checkAt: Long?,
    val ringing: RingingNow,
    val notices: List<Notice>,
)

internal data class RingingNow(val alarms: List<Alarm> = emptyList(), val timers: List<Timer> = emptyList()) {
    val isQuiet: Boolean get() = alarms.isEmpty() && timers.isEmpty()
}

/** A notification that stays while its reason does. */
internal sealed interface Notice {
    val key: Int

    data class Snoozed(override val key: Int, val label: String, val until: Long) : Notice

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

internal val Schedule.ringingNow: RingingNow
    get() {
        val ids = ringing.map(Ring::alarmId)
        return RingingNow(
            alarms = alarms.filter { it.id in ids },
            timers = timers.filter { it.state is TimerState.Ringing },
        )
    }

internal val Schedule.isRinging: Boolean get() = !ringingNow.isQuiet

/** The next time an alarm goes off, a snooze included. */
internal fun Schedule.nextAlarmAt(now: Moment): Long? {
    val snoozes = rings.mapNotNull(Ring::snoozedUntil).map { it.rebased(now).wall }
    return (alarms.mapNotNull { it.next(now)?.toInstant()?.toEpochMilli() } + snoozes).minOrNull()
}

internal fun Schedule.wanted(now: Moment): Wanted {
    val silence = now.silence.toMillis()
    val timerEnds = timers.mapNotNull { timer ->
        when (timer.state) {
            is TimerState.Running -> timer.state.end.elapsed
            is TimerState.Ringing -> timer.state.end.elapsed + silence
            is TimerState.Paused, is TimerState.Unanswered -> null
        }
    }
    val ringEnds = rings.mapNotNull(Ring::ringingSince).map { it.elapsed + silence }
    return Wanted(
        alarmAt = nextAlarmAt(now),
        checkAt = (timerEnds + ringEnds).minOrNull(),
        ringing = ringingNow,
        notices = notices(),
    )
}

private fun Schedule.notices(): List<Notice> {
    val snoozed = rings.mapNotNull { ring ->
        val label = alarms.find { it.id == ring.alarmId }?.label.orEmpty()
        ring.snoozedUntil?.let { Notice.Snoozed(key = ring.alarmId, label = label, until = it.wall) }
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
