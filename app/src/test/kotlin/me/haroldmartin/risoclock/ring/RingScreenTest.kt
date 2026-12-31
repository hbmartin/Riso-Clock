package me.haroldmartin.risoclock.ring

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.risoclock.look.ClockTheme
import me.haroldmartin.risoclock.sampleState
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.settings.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RingScreenTest {
    @get:Rule val ui = createComposeRule()

    private val actions = mutableListOf<RingAction>()

    private fun show(ringing: RingingNow, snoozedUntil: Long? = null) = ui.setContent {
        ClockTheme(ThemeChoice.Paper) {
            RingScreen(
                ringing = ringing,
                snoozedUntil = snoozedUntil,
                now = sampleState.now,
                text = sampleState.text,
                onAction = actions::add,
            )
        }
    }

    private val alarm = RingingNow(alarms = listOf(Alarm(id = 1, minuteOfDay = 0, label = "Morning run")))

    @Test
    fun oneTapSnoozes() {
        show(alarm)
        ui.onNodeWithText("Morning run").assertIsDisplayed()
        ui.onNodeWithText("Snooze").performClick()
        assertEquals(listOf(RingAction.Snooze), actions)
    }

    @Test
    fun aShortTouchDoesNotStop() {
        show(alarm)
        ui.onNodeWithText("Stop").performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(500)
        ui.onNodeWithText("Stop").performTouchInput { up() }
        ui.waitForIdle()
        assertTrue(actions.isEmpty())
    }

    @Test
    fun aHoldStops() {
        show(alarm)
        ui.onNodeWithText("Stop").performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(1_200)
        assertEquals(listOf(RingAction.StopAlarms), actions)
        ui.onNodeWithText("Stop").performTouchInput { up() }
    }

    @Test
    fun aScreenReaderStopsInOneStep() {
        show(alarm)
        ui.onNodeWithText("Stop").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(RingAction.StopAlarms), actions)
    }

    @Test
    fun aSnoozeSaysWhenItEnds() {
        show(RingingNow(), snoozedUntil = sampleState.now.plusMinutes(10).toInstant().toEpochMilli())
        ui.onNodeWithText("Snoozed until 14:42").assertIsDisplayed()
    }
}
