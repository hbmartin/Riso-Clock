@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.schedule

import java.time.DayOfWeek
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** All that must survive a restart. Everything the device is asked to do is worked out from this and the time. */
@Serializable
internal data class Schedule(
    val alarms: List<Alarm> = emptyList(),
    val rings: List<Ring> = emptyList(),
    val missed: List<Missed> = emptyList(),
    val timers: List<Timer> = emptyList(),
    val stopwatch: Stopwatch = Stopwatch(),
    /** Timer lengths in milliseconds, the one used last first. */
    val recentLengths: List<Long> = emptyList(),
    val lastId: Int = 0,
    /** True after the saved file turned out to be damaged, until the user has read about it. */
    val hasLostData: Boolean = false,
)

@Serializable
internal sealed interface Sound {
    /** The sound the device uses for alarms. */
    @Serializable
    @SerialName("default")
    data object Default : Sound

    @Serializable
    @SerialName("silent")
    data object Silent : Sound

    /** The sound inside the app. */
    @Serializable
    @SerialName("bundled")
    data object Bundled : Sound

    /** A sound of the device or a copy of the user's own file. */
    @Serializable
    @SerialName("custom")
    data class Custom(val uri: String, val name: String) : Sound
}

/** A city whose clock an alarm follows. */
@Serializable
internal data class CityClock(val id: String, val zone: String)

@Serializable
internal data class Alarm(
    val id: Int = 0,
    val minuteOfDay: Int,
    /** The weekdays it repeats on. Without any it rings once, on [date]. */
    val weekdays: Set<DayOfWeek> = emptySet(),
    /** Days since 1970-01-01. */
    val date: Long? = null,
    val label: String = "",
    val isEnabled: Boolean = true,
    val sound: Sound = Sound.Default,
    val isVibrating: Boolean = true,
    val snoozeMinutes: Int = DEFAULT_SNOOZE,
    val fadeSeconds: Int = 0,
    val city: CityClock? = null,
    /** The day a repeating alarm sits out, in days since 1970-01-01. */
    val skipped: Long? = null,
    /** Occurrences up to this wall-clock time have been dealt with. */
    val handled: Long = 0,
)

internal const val DEFAULT_SNOOZE = 10

/** An alarm that has gone off and has not been stopped. */
@Serializable
internal data class Ring(
    val alarmId: Int,
    /** The wall-clock time it was set for. */
    val due: Long,
    val state: RingState,
)

@Serializable
internal sealed interface RingState {
    @Serializable
    @SerialName("ringing")
    data class Ringing(val since: Stamp) : RingState

    @Serializable
    @SerialName("snoozed")
    data class Snoozed(val until: Stamp) : RingState
}

/** An alarm nobody answered. */
@Serializable
internal data class Missed(val alarmId: Int, val due: Long, val label: String)

@Serializable
internal data class Timer(val id: Int, val length: Long, val label: String = "", val state: TimerState)

@Serializable
internal sealed interface TimerState {
    /** Not running, with [left] milliseconds to go. */
    @Serializable
    @SerialName("paused")
    data class Paused(val left: Long) : TimerState

    @Serializable
    @SerialName("running")
    data class Running(val end: Stamp) : TimerState

    @Serializable
    @SerialName("ringing")
    data class Ringing(val end: Stamp) : TimerState

    /** It rang until it gave up. */
    @Serializable
    @SerialName("unanswered")
    data class Unanswered(val end: Long) : TimerState
}

@Serializable
internal data class Stopwatch(
    /** Milliseconds counted before [start]. */
    val counted: Long = 0,
    /** When it was last started, or null while it stands still. */
    val start: Stamp? = null,
    /** The total time at the end of each lap, the first lap first. */
    val laps: List<Long> = emptyList(),
)
