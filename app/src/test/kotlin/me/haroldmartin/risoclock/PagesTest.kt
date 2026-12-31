package me.haroldmartin.risoclock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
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
import me.haroldmartin.risoclock.ring.Need
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.Clockwork
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.at
import me.haroldmartin.risoclock.schedule.withAlarm
import me.haroldmartin.risoclock.schedule.withNewTimer
import me.haroldmartin.risoclock.schedule.withSkipped
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsState
import me.haroldmartin.risoclock.settings.Status
import me.haroldmartin.risoclock.settings.Tab
import org.junit.Assert.assertEquals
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
    private var missing by mutableStateOf(emptySet<Need>())

    private val actions = object : AppActions {
        override fun edit(edit: Settings.() -> Settings) {
            settings = settings.edit()
        }

        override fun retry() = Unit

        override fun change(edit: Schedule.(Moment) -> Schedule) {
            schedule = clockwork.change(edit)
        }
    }

    private fun open(tab: Tab) {
        settings = settings.copy(tab = tab)
        ui.setContent {
            App(
                state = sampleState.copy(
                    settings = SettingsState(settings, Status.Ready),
                    schedule = schedule,
                    now = clockwork.now.wall.atZone(clockwork.now.zone),
                    missing = missing,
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
}
