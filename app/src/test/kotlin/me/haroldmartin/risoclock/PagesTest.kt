package me.haroldmartin.risoclock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.time.LocalDate
import me.haroldmartin.risoclock.ring.Need
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.CityClock
import me.haroldmartin.risoclock.schedule.Clockwork
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.schedule.at
import me.haroldmartin.risoclock.schedule.withAlarm
import me.haroldmartin.risoclock.schedule.withNewTimer
import me.haroldmartin.risoclock.schedule.withSkipped
import me.haroldmartin.risoclock.schedule.withSwitched
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsState
import me.haroldmartin.risoclock.settings.Status
import me.haroldmartin.risoclock.settings.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The pages with a real schedule behind them, whose clock stands still at 6:00 on a Tuesday. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h740dp")
class PagesTest {
    @get:Rule val ui = createComposeRule()

    private val clockwork = Clockwork("2026-03-10T06:00")
    private var settings by mutableStateOf(start)
    private var schedule by mutableStateOf(Schedule())
    private var problem by mutableStateOf<StoreProblem?>(null)
    private var missing by mutableStateOf(emptySet<Need>())

    private val actions = object : AppActions {
        override fun edit(edit: Settings.() -> Settings) {
            settings = settings.edit()
        }

        override fun retry() = Unit

        override fun change(edit: Schedule.(Moment) -> Schedule) {
            schedule = clockwork.change(edit)
            problem = null
        }
    }

    private fun open(tab: Tab) {
        settings = settings.copy(tab = tab)
        ui.setContent {
            App(
                state = sampleState.copy(
                    settings = SettingsState(settings, Status.Ready),
                    schedule = schedule.takeUnless { problem == StoreProblem.CannotRead },
                    now = clockwork.now.wall.atZone(clockwork.now.zone),
                    missing = missing,
                    problem = problem,
                ),
                actions = actions,
            )
        }
    }

    private fun tap(text: String) {
        ui.onNodeWithText(text).performClick()
        ui.waitForIdle()
    }

    private fun tapIcon(name: String) {
        ui.onNodeWithContentDescription(name).performClick()
        ui.waitForIdle()
    }

    @Test
    fun aNewAlarmStartsAtSevenAndCountsOnlyOnceSaved() {
        open(Tab.Alarm)
        tap("Add alarm")
        assertTrue(schedule.alarms.isEmpty())
        ui.onNodeWithContentDescription("Monday").performScrollTo().performClick()
        tap("Save")
        assertEquals(listOf(at(7)), schedule.alarms.map(Alarm::minuteOfDay))
        assertEquals(listOf(setOf(DayOfWeek.MONDAY)), schedule.alarms.map(Alarm::weekdays))
        ui.onNodeWithText("07:00").assertIsDisplayed()
    }

    @Test
    fun cancelKeepsTheAlarmAsItWas() {
        actions.change { now -> withAlarm(Alarm(minuteOfDay = at(6, 45), label = "Run"), now) }
        open(Tab.Alarm)
        tap("06:45")
        tap("08")
        tap("Cancel")
        assertEquals(listOf(at(6, 45)), schedule.alarms.map(Alarm::minuteOfDay))
    }

    @Test
    fun aDeletedAlarmComesBackWithUndo() {
        actions.change { now ->
            withAlarm(Alarm(minuteOfDay = at(6, 45), weekdays = DayOfWeek.entries.toSet()), now)
                .withSkipped(id = 1, isSkipping = true, now = now)
        }
        val before = schedule.alarms
        open(Tab.Alarm)
        tap("06:45")
        ui.onNodeWithText("Delete alarm").performScrollTo()
        tap("Delete alarm")
        assertTrue(schedule.alarms.isEmpty())
        tap("Undo")
        assertEquals(before, schedule.alarms)
    }

    @Test
    fun theFirstTimerAsksForPermissionsOnce() {
        missing = setOf(Need.Battery)
        open(Tab.Timer)
        tap("5 min")
        assertEquals(listOf(5 * 60_000L), schedule.timers.map { it.length })
        ui.onNodeWithText("Before you rely on it").assertIsDisplayed()
        tapIcon("Back")
        tapIcon("Add timer")
        tap("5 min")
        ui.onNodeWithText("Before you rely on it").assertDoesNotExist()
        assertEquals(2, schedule.timers.size)
    }

    @Test
    fun theKeypadTypesALength() {
        open(Tab.Timer)
        listOf("1", "3", "0").forEach(::tap)
        tapIcon("Start")
        assertEquals(listOf(90_000L), schedule.timers.map { it.length })
    }

    @Test
    fun theTabIsRemembered() {
        open(Tab.Alarm)
        tap("Stopwatch")
        assertEquals(Tab.Stopwatch, settings.tab)
        ui.onNode(isSelectable() and hasText("Stopwatch")).assertIsSelected()
        tap("Start")
        assertTrue(schedule.stopwatch.start != null)
    }

    @Test
    fun aTapOnTheClockFillsTheScreenAndAnotherReturns() {
        open(Tab.Clock)
        ui.onNodeWithContentDescription("06:00, Tuesday, March 10").performClick()
        ui.onNodeWithText("Alarm").assertDoesNotExist()
        ui.onNodeWithContentDescription("06:00, Tuesday, March 10").performClick()
        ui.onNodeWithText("Alarm").assertIsDisplayed()
    }

    // Half of a split screen: the list needs the height that the disc for adding takes elsewhere.
    @Test
    @Config(qualifiers = "w360dp-h360dp")
    fun aShortWindowStillShowsWhatIsThere() {
        actions.change { now -> withAlarm(Alarm(minuteOfDay = at(6, 45)), now).withNewTimer(length = 300_000, now = now) }
        open(Tab.Alarm)
        ui.onNodeWithText("06:45").assertIsDisplayed()
        ui.onNodeWithContentDescription("Add alarm").assertIsDisplayed()
        tap("Timer")
        ui.onNodeWithText("Add label").assertIsDisplayed()
        tapIcon("Add timer")
        ui.onNodeWithText("Cancel").assertIsDisplayed()
    }

    @Test
    fun unreadableDataLeavesTheTypedTimerIntactForRetry() {
        problem = StoreProblem.CannotRead
        open(Tab.Timer)
        listOf("1", "3", "0").forEach(::tap)
        ui.onNodeWithContentDescription("Start").assertIsNotEnabled()
        assertTrue(schedule.timers.isEmpty())
        tap("Retry")
        tapIcon("Start")
        assertEquals(90_000L, schedule.timers.single().length)
    }

    @Test
    fun aSaveWarningFollowsAffectedTabsUntilRetry() {
        problem = StoreProblem.CannotSave
        open(Tab.Timer)
        ui.onNodeWithText("Retry").assertIsDisplayed()
        tap("Stopwatch")
        ui.onNodeWithText("Retry").assertIsDisplayed()
        tap("Alarm")
        tap("Retry")
        ui.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun retryMakesTheExistingAlarmDraftSavable() {
        problem = StoreProblem.CannotRead
        open(Tab.Alarm)
        tap("Add alarm")
        tap("08")
        ui.onNodeWithText("Save").assertIsNotEnabled()
        tap("Retry")
        tap("Save")
        assertEquals(at(8), schedule.alarms.single().minuteOfDay)
    }

    @Test
    fun stopwatchWaitsForReadableData() {
        problem = StoreProblem.CannotRead
        open(Tab.Stopwatch)
        ui.onNodeWithText("Start").assertIsNotEnabled()
        tap("Retry")
        tap("Start")
        assertTrue(schedule.stopwatch.start != null)
    }

    @Test
    fun aDateStillAheadInTheAlarmCityCanBeSelectedFromTokyo() {
        clockwork.travel("Asia/Tokyo")
        clockwork.setClock("2026-12-02T00:30")
        val newYork = CityClock(id = "C78", zone = "America/New_York")
        val today = LocalDate.of(2026, 12, 1).toEpochDay()
        actions.change { now -> withAlarm(Alarm(minuteOfDay = at(12), date = today, city = newYork), now) }
        open(Tab.Alarm)
        ui.onNodeWithText("Today", substring = true).assertIsDisplayed()
        tap("12:00")
        ui.onNodeWithText("Today").performScrollTo().performClick()
        ui.onNodeWithContentDescription("December 1, 2026", substring = true).assertIsEnabled().performClick()
        tap("Save")
        assertEquals(today, schedule.alarms.single().date)
    }

    @Test
    fun aTimeThatHasAlreadyPassedPreviewsTheSameDateThatSaveUses() {
        clockwork.setClock("2026-03-10T08:00")
        actions.change { now -> withAlarm(Alarm(minuteOfDay = at(9)), now) }
        open(Tab.Alarm)
        tap("09:00")
        tap("07")
        ui.onNodeWithText("Tomorrow").performScrollTo().assertIsDisplayed()
        tap("Save")
        assertEquals(LocalDate.of(2026, 3, 11).toEpochDay(), schedule.alarms.single().date)
        ui.onNodeWithText("Tomorrow").assertIsDisplayed()
    }

    @Test
    fun aDisabledAlarmKeepsItsPastDateWhenTheScheduleIsUnchanged() {
        actions.change { now -> withAlarm(Alarm(minuteOfDay = at(7)), now).withSwitched(1, false, now) }
        clockwork.setClock("2026-03-10T08:00")
        open(Tab.Alarm)
        tap("07:00")
        ui.onNodeWithText("Today").performScrollTo().assertIsDisplayed()
        tap("Save")
        assertEquals(LocalDate.of(2026, 3, 10).toEpochDay(), schedule.alarms.single().date)
        assertFalse(schedule.alarms.single().isEnabled)
    }
}
