package me.haroldmartin.risoclock.schedule

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Everything about the device's clocks that a decision depends on, read once. */
internal data class Moment(
    val wall: Instant,
    /** Milliseconds since the device started, sleep included. Setting the clock doesn't change it. */
    val elapsed: Long,
    /** How many times the device has started, which says whether an [elapsed] value is still meaningful. */
    val boot: Int,
    val zone: ZoneId,
    /** How long an alarm or timer rings before it gives up. */
    val silence: Duration = Duration.ofMinutes(DEFAULT_SILENCE),
) {
    /** False on a device that lost its clock and has not been set yet. */
    val isClockSet: Boolean get() = wall > firstRelease
}

internal const val DEFAULT_SILENCE = 10L
private val firstRelease = Instant.parse("2026-01-01T00:00:00Z")

/**
 * A point in time on both clocks. Until the device restarts the [elapsed] side is right, whatever happens to the wall
 * clock. After a restart only the [wall] side means anything.
 */
@Serializable
internal data class Stamp(val elapsed: Long, val wall: Long, val boot: Int)

internal fun Moment.stamp(millisFromNow: Long = 0) = Stamp(
    elapsed = elapsed + millisFromNow,
    wall = wall.toEpochMilli() + millisFromNow,
    boot = boot,
)

internal fun hasWallTime(millis: Long): Boolean = millis > firstRelease.toEpochMilli()

internal val Stamp.target: String get() = "$boot/$elapsed"

/** After a restart, neither elapsed time nor an unset wall clock can tell us how long has passed. */
internal fun Stamp.isUsable(now: Moment): Boolean =
    boot == now.boot || (now.isClockSet && hasWallTime(wall))

/** The same point in time, with both sides right as of [now]. */
internal fun Stamp.rebased(now: Moment): Stamp = now.stamp(millisFromNow = millisFrom(now))

/** Milliseconds from [now] until this point, negative when it has passed. */
internal fun Stamp.millisFrom(now: Moment): Long =
    if (boot == now.boot) elapsed - now.elapsed else wall - now.wall.toEpochMilli()

internal fun Stamp.hasPassed(now: Moment): Boolean = millisFrom(now) <= 0
