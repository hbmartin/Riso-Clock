package me.haroldmartin.risoclock.world

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A point on Earth in degrees, north and east positive. */
internal data class Place(val latitude: Double, val longitude: Double)

/**
 * A stretch of darkness inside a window of time. [sunset] and [sunrise] are null where the window cuts the night off,
 * or where the sun stays down.
 */
internal data class Night(val start: Instant, val end: Instant, val sunset: Instant?, val sunrise: Instant?)

private val epoch: Instant = Instant.parse("2000-01-01T12:00:00Z")
private val step: Duration = Duration.ofMinutes(10)
private val precision: Duration = Duration.ofSeconds(15)
private const val SECONDS_PER_DAY = 86_400.0

// The sun's upper edge touches a flat horizon when its center is this far below, refraction included.
private const val HORIZON = -0.833

// Low-precision solar coordinates from the Astronomical Almanac, good to about a hundredth of a degree until 2050.
private const val MEAN_LONGITUDE = 280.460
private const val MEAN_LONGITUDE_RATE = 0.9856474
private const val MEAN_ANOMALY = 357.528
private const val MEAN_ANOMALY_RATE = 0.9856003
private const val CENTER_FIRST = 1.915
private const val CENTER_SECOND = 0.020
private const val OBLIQUITY = 23.439
private const val SIDEREAL = 280.46061837
private const val SIDEREAL_RATE = 360.98564736629

private fun Double.toRadians() = Math.toRadians(this)

/** How high the sun stands over [Place] at [time], in degrees. Below zero it is under the horizon. */
internal fun Place.sunAltitude(time: Instant): Double {
    val days = Duration.between(epoch, time).seconds / SECONDS_PER_DAY
    val anomaly = (MEAN_ANOMALY + MEAN_ANOMALY_RATE * days).toRadians()
    val center = CENTER_FIRST * sin(anomaly) + CENTER_SECOND * sin(2 * anomaly)
    val ecliptic = (MEAN_LONGITUDE + MEAN_LONGITUDE_RATE * days + center).toRadians()
    val tilt = OBLIQUITY.toRadians()
    val declination = asin(sin(tilt) * sin(ecliptic))
    val ascension = atan2(cos(tilt) * sin(ecliptic), cos(ecliptic))
    val hourAngle = (SIDEREAL + SIDEREAL_RATE * days + longitude).toRadians() - ascension
    val height = sin(latitude.toRadians()) * sin(declination) +
        cos(latitude.toRadians()) * cos(declination) * cos(hourAngle)
    return Math.toDegrees(asin(height))
}

internal fun Place.isDark(time: Instant): Boolean = sunAltitude(time) < HORIZON

/** The nights between [from] and [until], earliest first. Polar day gives none and polar night gives one. */
internal fun Place.nights(from: Instant, until: Instant): List<Night> {
    val edges = generateSequence(from) { it + step }
        .takeWhile { it < until }
        .mapNotNull { start -> edgeBetween(start = start, end = minOf(start + step, until)) }
        .toList()
    return (listOf(from) + edges + until).zipWithNext { start, end ->
        Night(start = start, end = end, sunset = start.takeIf { it in edges }, sunrise = end.takeIf { it in edges })
    }.filter { night -> isDark(night.start + Duration.between(night.start, night.end).dividedBy(2)) }
}

// The moment between two times when day turns to night or back, if it does.
private fun Place.edgeBetween(start: Instant, end: Instant): Instant? {
    val isDarkFirst = isDark(start)
    return if (isDarkFirst == isDark(end)) {
        null
    } else {
        generateSequence(start to end) { (low, high) ->
            val middle = low + Duration.between(low, high).dividedBy(2)
            if (isDark(middle) == isDarkFirst) middle to high else low to middle
        }.firstOrNull { (low, high) -> Duration.between(low, high) <= precision }?.second
    }
}
