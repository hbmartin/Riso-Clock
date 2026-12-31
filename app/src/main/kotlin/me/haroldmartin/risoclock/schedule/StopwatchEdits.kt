package me.haroldmartin.risoclock.schedule

internal val Stopwatch.isRunning: Boolean get() = start != null

internal fun Stopwatch.total(now: Moment): Long = counted - (start?.millisFrom(now) ?: 0).coerceAtMost(0)

internal fun Stopwatch.started(now: Moment): Stopwatch = if (isRunning) this else copy(start = now.stamp())

internal fun Stopwatch.stopped(now: Moment): Stopwatch = copy(counted = total(now), start = null)

internal fun Stopwatch.withLap(now: Moment): Stopwatch = if (isRunning) copy(laps = laps + total(now)) else this

/** The length of each lap, the first lap first. */
internal val Stopwatch.lapLengths: List<Long>
    get() = (listOf(0L) + laps).zipWithNext { before, after -> after - before }
