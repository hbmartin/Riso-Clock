package me.haroldmartin.risoclock.schedule

internal val Stopwatch.isRunning: Boolean get() = start != null

internal fun Stopwatch.total(now: Moment): Long {
    val since = start?.takeIf { it.isUsable(now) }?.millisFrom(now) ?: 0
    return maxOf(counted - since.coerceAtMost(0), laps.lastOrNull() ?: 0)
}

/** Count downtime once. Keep the wall time for the next restart in sync without changing elapsed time. */
internal fun Stopwatch.settled(now: Moment): Stopwatch = when {
    start == null -> this
    // While the clock is unset, only checkpoint a run that never had a valid wall time on this boot.
    !now.isClockSet && (start.boot != now.boot || hasWallTime(start.wall)) -> this
    else -> copy(counted = total(now), start = now.stamp())
}

internal fun Stopwatch.started(now: Moment): Stopwatch = if (isRunning) this else copy(start = now.stamp())

internal fun Stopwatch.stopped(now: Moment): Stopwatch = copy(counted = total(now), start = null)

internal fun Stopwatch.withLap(now: Moment): Stopwatch = if (isRunning) copy(laps = laps + total(now)) else this

/** The length of each lap, the first lap first. */
internal val Stopwatch.lapLengths: List<Long>
    get() = (listOf(0L) + laps).zipWithNext { before, after -> after - before }
