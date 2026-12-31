package preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.AppState
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.CityClock
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Ring
import me.haroldmartin.risoclock.schedule.RingState
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.Stamp
import me.haroldmartin.risoclock.schedule.Stopwatch
import me.haroldmartin.risoclock.schedule.Timer
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.stamp
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsState
import me.haroldmartin.risoclock.settings.Status
import me.haroldmartin.risoclock.world.readCities

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

internal val sampleNow: ZonedDateTime = ZonedDateTime.parse("2027-03-24T10:09:00+01:00[Europe/Paris]")

internal val sampleMoment = Moment(
    wall = sampleNow.toInstant(),
    elapsed = 100 * HOUR,
    boot = 1,
    zone = sampleNow.zone,
)

private val workdays = DayOfWeek.entries.take(5).toSet()

internal val sampleAlarms = listOf(
    Alarm(id = 1, minuteOfDay = 6 * 60 + 45, weekdays = workdays, label = "Morning run"),
    Alarm(id = 2, minuteOfDay = 8 * 60, weekdays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), isEnabled = false),
    Alarm(id = 3, minuteOfDay = 9 * 60 + 55, weekdays = workdays, label = "Tea"),
    Alarm(id = 4, minuteOfDay = 15 * 60 + 30, date = LocalDate.of(2027, 3, 26).toEpochDay(), label = "Train to Lyon"),
    Alarm(
        id = 5,
        minuteOfDay = 9 * 60,
        weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        label = "Call the office",
        city = CityClock(id = "C78", zone = "America/New_York"),
        skipped = LocalDate.of(2027, 3, 24).toEpochDay(),
    ),
)

private fun endingIn(millis: Long): Stamp = sampleMoment.stamp(millisFromNow = millis)

internal val sampleTimers = listOf(
    Timer(id = 6, length = 25 * MINUTE, label = "Bread", state = TimerState.Running(endingIn(17 * MINUTE + 12_000))),
    Timer(id = 7, length = 3 * MINUTE, label = "Tea", state = TimerState.Running(endingIn(42_000))),
    Timer(id = 8, length = 90 * MINUTE, state = TimerState.Paused(65 * MINUTE + 9_000)),
)

internal val sampleSchedule = Schedule(
    alarms = sampleAlarms,
    rings = listOf(Ring(alarmId = 3, due = 0, state = RingState.Snoozed(endingIn(6 * MINUTE)))),
    timers = sampleTimers,
    stopwatch = Stopwatch(counted = 4 * MINUTE + 32_430, laps = listOf(61_250, 128_770, 199_040)),
    lastId = 8,
)

// New York, then Tokyo, San Francisco, Delhi, Reykjavik and Sydney.
internal val sampleSettings = Settings(
    home = "C78",
    cities = listOf("C139", "C228", "C258", "C144", "C154"),
)

@Composable
internal fun sampleState(settings: Settings = sampleSettings, schedule: Schedule = sampleSchedule) = AppState(
    settings = SettingsState(settings = settings, status = Status.Ready),
    schedule = schedule,
    cities = LocalResources.current.readCities(),
    now = sampleNow,
    text = TimeText(locale = LocalConfiguration.current.locales[0], is24Hour = true),
)

internal object NoActions : AppActions {
    override fun edit(edit: Settings.() -> Settings) = Unit

    override fun retry() = Unit

    override fun change(edit: Schedule.(Moment) -> Schedule) = Unit
}
