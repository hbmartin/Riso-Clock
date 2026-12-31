package me.haroldmartin.risoclock.timer

import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Timer
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.left

/** The ticks of a ring: as many as an hour has minutes and a minute has seconds. */
internal const val TICKS = 60

private const val SECOND = 1000L
private const val MINUTE = 60 * SECOND
private const val HOUR = 60 * MINUTE

// Milliseconds as whole units, rounded up, so that a timer reaches zero only when it ends.
private fun Long.upTo(unit: Long): Long = (this + unit - 1) / unit

private fun Timer.isInLastMinute(left: Long) = state is TimerState.Running && left <= MINUTE

// The ticks that are left of sixty. A timer with an added minute can have more left than it started with.
private fun Timer.sharedTicks(left: Long): Int {
    val ticks = (left * TICKS).upTo(length.coerceAtLeast(1))
    return ticks.coerceAtMost(TICKS.toLong()).toInt()
}

/** The ring's ticks: the share of the time left, or the seconds of the last minute. */
internal fun Timer.ticks(now: Moment): Int {
    val left = left(now)
    return when {
        left <= 0 -> 0
        isInLastMinute(left) -> left.upTo(SECOND).toInt()
        else -> sharedTicks(left)
    }
}

/** "1:05:09" or "5:09". */
internal fun clockText(millis: Long): String {
    val seconds = millis.upTo(SECOND)
    val parts = listOf(seconds / (HOUR / SECOND), seconds / TICKS % TICKS, seconds % TICKS)
    return parts.dropWhile { it == 0L }.ifEmpty { listOf(0L) }.let { if (it.size == 1) listOf(0L) + it else it }
        .mapIndexed { index, part -> if (index == 0) part.toString() else part.toString().padStart(2, '0') }
        .joinToString(":")
}

/** How a running timer writes the time left: whole minutes first, then the seconds of the last one. */
internal sealed interface TimeLeft {
    data class Minutes(val minutes: Int) : TimeLeft

    data class Seconds(val seconds: Int) : TimeLeft
}

internal fun Timer.timeLeft(now: Moment): TimeLeft {
    val left = left(now).coerceAtLeast(0)
    return if (isInLastMinute(left)) {
        TimeLeft.Seconds(left.upTo(SECOND).toInt())
    } else {
        TimeLeft.Minutes(left.upTo(MINUTE).toInt())
    }
}

/** Milliseconds until any of these timers looks different, or null when none is running. */
internal fun List<Timer>.nextChange(now: Moment): Long? = filter { it.state is TimerState.Running && it.left(now) > 0 }
    .minOfOrNull { timer -> timer.nextChange(timer.left(now)) }

private fun Timer.nextChange(left: Long): Long {
    if (left <= MINUTE) return (left - 1) % SECOND + 1
    // The next tick goes out once no more is left than the others stand for.
    val untilTick = left - (sharedTicks(left) - 1) * length / TICKS
    return minOf((left - 1) % MINUTE + 1, untilTick)
}
