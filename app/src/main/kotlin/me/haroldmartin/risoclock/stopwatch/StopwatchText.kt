package me.haroldmartin.risoclock.stopwatch

import android.content.res.Resources
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Stopwatch
import me.haroldmartin.risoclock.schedule.isUsable
import me.haroldmartin.risoclock.schedule.lapLengths
import me.haroldmartin.risoclock.schedule.total

private const val SECOND = 1000L
private const val HUNDREDTH = 10L
private const val PER_UNIT = 60L
private const val PER_SECOND = 100L

/** "5:09" while it runs, "5:09.43" to the hundredth when it stands still. Both cut off what isn't full. */
internal fun stopwatchText(millis: Long, isExact: Boolean): String {
    val seconds = millis / SECOND
    val hours = seconds / (PER_UNIT * PER_UNIT)
    val minutes = seconds / PER_UNIT % PER_UNIT
    val head = if (hours > 0) "$hours:${minutes.twoDigits()}" else minutes.toString()
    val tail = if (isExact) ".${(millis / HUNDREDTH % PER_SECOND).twoDigits()}" else ""
    return "$head:${(seconds % PER_UNIT).twoDigits()}$tail"
}

private fun Long.twoDigits() = toString().padStart(2, '0')

/** Milliseconds until the running time shows the next second, or null when it stands still. */
internal fun Stopwatch.nextChange(now: Moment): Long? =
    if (start?.isUsable(now) == true) SECOND - total(now) % SECOND else null

/** The seconds of the current minute as ticks on the ring. */
internal fun Stopwatch.ticks(now: Moment): Int = (total(now) / SECOND % PER_UNIT).toInt()

/** The total and every lap as plain text to send. */
internal fun Stopwatch.report(resources: Resources, now: Moment): String {
    val total = resources.getString(R.string.share_total, stopwatchText(millis = total(now), isExact = true))
    val laps = lapLengths.zip(laps).mapIndexed { index, (length, end) ->
        resources.getString(
            R.string.share_lap,
            index + 1,
            stopwatchText(millis = length, isExact = true),
            stopwatchText(millis = end, isExact = true),
        )
    }
    return (listOf(total) + laps).joinToString("\n")
}
