package me.haroldmartin.risoclock.schedule

internal val Stopwatch.isRunning: Boolean get() = start != null

internal fun Stopwatch.total(now: Moment): Long {
    val since = start?.takeIf { it.isUsable(now) }?.millisFrom(now) ?: 0
    return maxOf(counted - since.coerceAtMost(0), laps.lastOrNull() ?: 0)
}

/** Count time spent off once, then ignore wall-clock changes until the next boot. */
internal fun Stopwatch.settled(now: Moment): Stopwatch =
    if (start != null && start.boot != now.boot && now.isClockSet) {
        copy(counted = total(now), start = now.stamp())
    } else {
        this
    }

internal fun Stopwatch.started(now: Moment): Stopwatch = if (isRunning) this else copy(start = now.stamp())

internal fun Stopwatch.stopped(now: Moment): Stopwatch = copy(counted = total(now), start = null)

internal fun Stopwatch.withLap(now: Moment): Stopwatch = if (isRunning) copy(laps = laps + total(now)) else this

/** The length of each lap, the first lap first. */
internal val Stopwatch.lapLengths: List<Long>
    get() = (listOf(0L) + laps).zipWithNext { before, after -> after - before }
