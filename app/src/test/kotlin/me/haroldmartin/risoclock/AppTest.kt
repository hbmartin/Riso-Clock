package me.haroldmartin.risoclock

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsModel
import me.haroldmartin.risoclock.settings.SettingsStore
import me.haroldmartin.risoclock.settings.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule val ui = createComposeRule()

    private class Memory : SettingsStore {
        var saved = start
        var fail = false
        var readGate: CompletableDeferred<Unit>? = null
        var writeGate: CompletableDeferred<Unit>? = null
        var readCount = 0
        val writes = mutableListOf<Settings>()
        var failWrite: Int? = null

        override suspend fun read(): Settings {
            readCount++
            readGate?.await()
            return if (fail) throw IOException() else saved
        }

        override suspend fun save(settings: Settings) {
            writes.add(settings)
            writeGate?.await()
            if (fail || failWrite == writes.size) throw IOException()
            saved = settings
        }
    }

    private val store = Memory()

    private fun openSettings(keyboard: Boolean = false) {
        ui.setContent {
            val input = LocalInputModeManager.current
            LaunchedEffect(keyboard) {
                if (keyboard) input.requestInputMode(InputMode.Keyboard)
            }
            val model = androidx.compose.runtime.remember { SettingsModel(store) }
            val state by model.state.collectAsState()
            App(state = sampleState.copy(settings = state), actions = actionsOf(model))
        }
        ui.onNodeWithContentDescription("Settings").performClick()
    }

    @Test
    fun defaultsAndCommittedPreferences() {
        openSettings()
        ui.onNodeWithText("System").assertIsSelected()
        ui.onNodeWithText("Hardware paging").performScrollTo().assertIsOn().performClick().assertIsOff()
        ui.onNodeWithText("Ink").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Settings").assertHasClickAction()
        assertEquals(start.copy(theme = ThemeChoice.Ink, isHardwarePagingEnabled = false), store.saved)
    }

    @Test
    fun keyboardFocusSurvivesSlowWrite() {
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        openSettings(keyboard = true)
        val ink = ui.onNodeWithText("Ink")
        ink.performSemanticsAction(SemanticsActions.RequestFocus)
        ink.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        ink.assertIsFocused().assertIsEnabled()
        ui.onNodeWithText("Hardware paging").assertIsEnabled()
        ui.onNodeWithText("System").assertIsSelected()
        gate.complete(Unit)
        ink.assertIsSelected().assertIsFocused()
    }

    @Test
    fun pagingDuringThemeSavePersistsBothEditsInOrder() {
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        openSettings()
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        ui.onNodeWithText("Hardware paging").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(listOf(start.copy(theme = ThemeChoice.Ink, isHardwarePagingEnabled = true)), store.writes)
        gate.complete(Unit)
        ui.onNodeWithText("Ink").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsOff()
        assertEquals(start.copy(theme = ThemeChoice.Ink, isHardwarePagingEnabled = false), store.saved)
        assertEquals(2, store.writes.size)
    }

    @Test
    fun repeatedOffRequestsDuringSlowSaveStayOff() {
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        openSettings()
        val paging = ui.onNodeWithText("Hardware paging").performScrollTo()
        paging.assertIsOn().performClick().assertIsOn().performClick()
        gate.complete(Unit)
        paging.assertIsOff()
        assertEquals(listOf(start.copy(isHardwarePagingEnabled = false)), store.writes)
        paging.performClick().assertIsOn()
    }

    @Test
    fun repeatedOffRequestDuringWriteRetryStaysOff() {
        store.failWrite = 1
        openSettings()
        val paging = ui.onNodeWithText("Hardware paging").performScrollTo()
        paging.performClick()
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        ui.onNodeWithText("Retry").performScrollTo().performClick()
        paging.performScrollTo().assertIsOn().performClick()
        gate.complete(Unit)
        paging.assertIsOff()
        assertEquals(false, store.saved.isHardwarePagingEnabled)
        assertEquals(2, store.writes.size)
    }

    @Test
    fun writeRetryKeepsItsTargetUntilTheSaveFinishes() {
        store.failWrite = 1
        openSettings()
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        val retry = ui.onNodeWithText("Retry").performScrollTo()
        val bounds = retry.fetchSemanticsNode().boundsInRoot
        retry.performClick()
        assertEquals(bounds, retry.fetchSemanticsNode().boundsInRoot)
        retry.performClick()
        ui.waitForIdle()
        assertEquals(2, store.writes.size)
        gate.complete(Unit)
        retry.assertDoesNotExist()
        ui.onNodeWithText("Ink").assertIsSelected()
        assertEquals(ThemeChoice.Ink, store.saved.theme)
        assertEquals(2, store.writes.size)
    }

    @Test
    fun queuedEditsCoalesceAndRetryFromLastSuccessfulWrite() {
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        store.failWrite = 2
        openSettings()
        ui.onNodeWithText("Paper").performScrollTo().performClick()
        ui.onNodeWithText("Hardware paging").performScrollTo().performClick()
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        gate.complete(Unit)
        ui.onNodeWithText("Paper").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsOn()
        assertEquals(start.copy(theme = ThemeChoice.Paper, isHardwarePagingEnabled = true), store.saved)
        val desired = start.copy(theme = ThemeChoice.Ink, isHardwarePagingEnabled = false)
        assertEquals(listOf(store.saved, desired), store.writes)
        ui.onNodeWithText("Retry").performScrollTo().performClick()
        ui.onNodeWithText("Ink").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsOff()
        assertEquals(desired, store.saved)
    }

    @Test
    fun editingAfterFailedSavePreservesOtherQueuedChanges() {
        val gate = CompletableDeferred<Unit>()
        store.writeGate = gate
        store.failWrite = 1
        openSettings()
        ui.onNodeWithText("Paper").performScrollTo().performClick()
        ui.onNodeWithText("Hardware paging").performScrollTo().performClick()
        gate.complete(Unit)
        ui.onNodeWithText("Retry").assertExists()
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        ui.onNodeWithText("Ink").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsOff()
        assertEquals(start.copy(theme = ThemeChoice.Ink, isHardwarePagingEnabled = false), store.saved)
    }

    @Test
    fun togglingAgainAfterFailureUsesTheVisibleSwitch() {
        store.failWrite = 1
        openSettings()
        val paging = ui.onNodeWithText("Hardware paging").performScrollTo()
        paging.performClick().assertIsOn()
        ui.onNodeWithText("Retry").assertExists()
        paging.performScrollTo().performClick().assertIsOff()
        assertEquals(false, store.saved.isHardwarePagingEnabled)
    }

    @Test
    fun slowReadRetryKeepsSettingsVisibleAndProtectsStoredValues() {
        store.fail = true
        store.saved = start.copy(theme = ThemeChoice.Paper, isHardwarePagingEnabled = false)
        openSettings(keyboard = true)
        store.fail = false
        val gate = CompletableDeferred<Unit>()
        store.readGate = gate
        val retry = ui.onNodeWithText("Retry")
        retry.performSemanticsAction(SemanticsActions.RequestFocus)
        retry.performKeyInput { pressKey(Key.Enter) }
        retry.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        ui.onNodeWithText("Hardware paging").assertIsNotEnabled()
        assertEquals(2, store.readCount)
        gate.complete(Unit)
        ui.onNodeWithText("Paper").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsEnabled().assertIsOff()
    }

    @Test
    fun failedReadDoesNotOverwritePreferences() {
        store.saved = start.copy(theme = ThemeChoice.Paper, isHardwarePagingEnabled = false)
        store.fail = true
        openSettings()
        ui.onNodeWithText("Could not load settings. Using defaults.").assertExists()
        store.fail = false
        ui.onNodeWithText("Retry").performScrollTo().performClick()
        ui.onNodeWithText("Paper").assertIsSelected()
        ui.onNodeWithText("Hardware paging").assertIsOff()
    }

    @Test
    fun failedWriteRetainsSelectionAndCanRetry() {
        openSettings()
        store.fail = true
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        ui.onNodeWithText("System").assertIsSelected()
        assertEquals(start, store.saved)
        store.fail = false
        ui.onNodeWithText("Retry").performScrollTo().performClick()
        ui.onNodeWithText("Ink").assertIsSelected()
        assertEquals(ThemeChoice.Ink, store.saved.theme)
    }

    private fun focusLongItem() {
        ui.onNodeWithText("Diagnostics").performScrollTo().performClick()
        ui.onNodeWithText("Long item").performScrollTo().performClick()
        ui.onNodeWithTag("test-pane").performScrollTo().performSemanticsAction(SemanticsActions.RequestFocus)
        ui.onNodeWithText("Focus · Read-only pane", substring = true).assertExists()
    }

    @Test
    fun focusedPanePagesInBothDirections() {
        openSettings()
        focusLongItem()
        ui.onNodeWithTag("test-pane").performKeyInput { pressKey(Key.VolumeDown) }
        ui.onNodeWithText("Last page movement · Forward", substring = true).assertExists()
        ui.onNodeWithTag("test-pane").performKeyInput { pressKey(Key.VolumeUp) }
        ui.onNodeWithText("Last page movement · Backward", substring = true).assertExists()
    }

    @Test
    fun disabledHardwarePagingLeavesTheViewportStill() {
        openSettings()
        ui.onNodeWithText("Hardware paging").performScrollTo().performClick().assertIsOff()
        focusLongItem()
        ui.onNodeWithTag("test-pane").performKeyInput { pressKey(Key.VolumeDown) }
        ui.onNodeWithText("Last page movement · None", substring = true).assertExists()
    }

    @Test
    fun debugFixturesAreIsolated() {
        openSettings()
        ui.onNodeWithText("Diagnostics").performScrollTo().performClick()
        ui.onNodeWithText("Write failure").performScrollTo().performClick()
        ui.onNodeWithText("Retry").performScrollTo().performClick()
        ui.onNodeWithText("Ink").performScrollTo().performClick()
        ui.onNodeWithText("Reset").performScrollTo().performClick()
        ui.onNodeWithText("No items").assertExists()
        assertEquals(start, store.saved)
    }
}
