package me.haroldmartin.risoclock.schedule

import me.haroldmartin.risoclock.schedule.TimerState.Paused
import me.haroldmartin.risoclock.schedule.TimerState.Ringing
import me.haroldmartin.risoclock.schedule.TimerState.Running
import me.haroldmartin.risoclock.schedule.TimerState.Unanswered
import kotlin.math.roundToLong

private const val SECOND = 1000L
private const val MINUTE = 60 * SECOND
private const val LENGTHS_KEPT = 5
private val firstLengths = listOf(3, 5, 10, 20, 45).map { it * MINUTE }

internal val Timer.isActive: Boolean get() = state is Running || state is Ringing

/** Milliseconds left on the timer, negative while it rings. */
internal fun Timer.left(now: Moment): Long = when (state) {
    is Paused -> state.left
    is Running -> state.end.millisFrom(now)
    is Ringing -> state.end.millisFrom(now)
    is Unanswered -> 0
}

/** The lengths to offer: the ones used lately, filled up with common ones. */
internal val Schedule.quickLengths: List<Long>
    get() = (recentLengths + firstLengths).toSet().take(LENGTHS_KEPT).sorted()

/** Adds a timer of [length] milliseconds and starts it. */
internal fun Schedule.withNewTimer(length: Long, now: Moment): Schedule {
    val timer = Timer(id = lastId + 1, length = length, state = running(left = length, now = now))
    return copy(
        timers = timers + timer,
        lastId = timer.id,
        recentLengths = (listOf(length) + recentLengths).distinct().take(LENGTHS_KEPT),
    )
}

internal fun Schedule.withTimerStarted(id: Int, now: Moment): Schedule = changing(id) {
    if (state is Paused) copy(state = running(left = state.left, now = now)) else this
}

internal fun Schedule.withTimerPaused(id: Int, now: Moment): Schedule = changing(id) {
    if (state is Running) copy(state = Paused(left(now))) else this
}

/** Back to its full length, standing still. */
internal fun Schedule.withTimerReset(id: Int): Schedule = changing(id) { copy(state = Paused(length)) }

/** Adds a minute to what is left. A timer that has ended starts again with that minute. */
internal fun Schedule.withMinuteAdded(id: Int, now: Moment): Schedule = changing(id) {
    when (state) {
        is Paused -> copy(state = Paused(state.left + MINUTE))
        is Running -> copy(state = running(left = left(now) + MINUTE, now = now))
        is Ringing, is Unanswered -> copy(state = running(left = MINUTE, now = now))
    }
}

internal fun Schedule.withTimerLabel(id: Int, label: String): Schedule = changing(id) { copy(label = label) }

internal fun Schedule.withoutTimer(id: Int): Schedule = copy(timers = timers.filter { it.id != id })

/** Ends every timer that rings now. */
internal fun Schedule.withTimersStopped(): Schedule =
    copy(timers = timers.map { if (it.state is Ringing) it.copy(state = Paused(it.length)) else it })

private fun Schedule.changing(id: Int, change: Timer.() -> Timer): Schedule =
    copy(timers = timers.map { if (it.id == id) it.change() else it })

// Every timer ends on a whole second of the same clock, so all of them count their last minute on one beat and the
// screen changes once a second however many there are.
private fun running(left: Long, now: Moment): Running {
    val end = ((now.elapsed + left).toDouble() / SECOND).roundToLong() * SECOND
    return Running(now.stamp(millisFromNow = end - now.elapsed))
}
