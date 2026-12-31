package me.haroldmartin.risoclock.schedule

import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.minutes

/** A device whose clocks move only when the test says so. */
internal class Clockwork(local: String, zone: String = "Europe/Berlin") {
    var now = Moment(
        wall = ZonedDateTime.of(LocalDateTime.parse(local), ZoneId.of(zone)).toInstant(),
        elapsed = 5_000_000,
        boot = 1,
        zone = ZoneId.of(zone),
    )
    var schedule = Schedule()

    fun change(edit: Schedule.(Moment) -> Schedule): Schedule {
        schedule = schedule.settled(now).edit(now).settled(now)
        return schedule
    }

    fun pass(time: kotlin.time.Duration): Schedule {
        now = now.copy(
            wall = now.wall.plusMillis(time.inWholeMilliseconds),
            elapsed = now.elapsed + time.inWholeMilliseconds,
        )
        return change { this }
    }

    /** Moves time on in one step, as a device that was asleep does. */
    fun passUntil(local: String, zone: ZoneId = now.zone): Schedule {
        val target = ZonedDateTime.of(LocalDateTime.parse(local), zone).toInstant()
        return pass(Duration.between(now.wall, target).toMinutes().minutes)
    }

    fun restart(downFor: kotlin.time.Duration = 1.minutes): Schedule {
        now = now.copy(
            wall = now.wall.plusMillis(downFor.inWholeMilliseconds),
            elapsed = 20_000,
            boot = now.boot + 1,
        )
        return change { this }
    }

    fun setClock(local: String): Schedule {
        now = now.copy(wall = ZonedDateTime.of(LocalDateTime.parse(local), now.zone).toInstant())
        return change { this }
    }

    fun travel(zone: String): Schedule {
        now = now.copy(zone = ZoneId.of(zone))
        return change { this }
    }

    /** The next alarm as a local time in the device's zone. */
    fun nextAlarm(): String? = schedule.nextAlarmAt(now)?.let {
        java.time.Instant.ofEpochMilli(it).atZone(now.zone).toLocalDateTime().toString()
    }
}

internal fun at(hour: Int, minute: Int = 0) = hour * 60 + minute
