package me.haroldmartin.risoclock.ring

import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import me.haroldmartin.risoclock.clock
import me.haroldmartin.risoclock.look.ClockTheme
import me.haroldmartin.risoclock.look.rememberNow
import me.haroldmartin.risoclock.look.rememberTimeText
import me.haroldmartin.risoclock.schedule.ringingAt
import me.haroldmartin.risoclock.schedule.ringingNow
import me.haroldmartin.risoclock.schedule.snoozedUntil
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SideButtons
import me.haroldmartin.risoclock.settings.ThemeChoice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val FAREWELL = 2_500L

private val volumeKeys = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)
private val sideKeys = volumeKeys + setOf(
    KeyEvent.KEYCODE_PAGE_UP,
    KeyEvent.KEYCODE_PAGE_DOWN,
    KeyEvent.KEYCODE_CAMERA,
    KeyEvent.KEYCODE_FOCUS,
    KeyEvent.KEYCODE_HEADSETHOOK,
)

/** What fills the screen while something rings, over the lock screen too. */
internal class RingActivity : ComponentActivity() {
    private val themes by lazy { clock.settings.settings.catch { emit(Settings()) }.map { it.theme } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        volumeControlStream = AudioManager.STREAM_ALARM
        enableEdgeToEdge()
        // Now that the app is visible the system lets the sound start, if it refused before.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { clock.engine.catchUp() } }
        setContent {
            val schedule by clock.engine.schedule.collectAsStateWithLifecycle(initialValue = null)
            val theme by themes.collectAsStateWithLifecycle(ThemeChoice.Paper)
            ClockTheme(theme) {
                val known = schedule ?: return@ClockTheme
                val ringing = known.ringingNow
                val snoozedUntil = known.rings.mapNotNull { it.snoozedUntil?.wall }.minOrNull()
                RingScreen(
                    ringing = ringing,
                    snoozedUntil = snoozedUntil,
                    now = rememberNow(),
                    text = rememberTimeText(),
                    onAction = { action -> act(action, ringing.targets) },
                )
                if (ringing.isQuiet) {
                    LaunchedEffect(snoozedUntil) {
                        if (snoozedUntil != null) delay(FAREWELL)
                        finish()
                    }
                }
            }
        }
    }

    private fun act(action: RingAction, targets: Set<String>) {
        lifecycleScope.launch {
            clock.engine.change { now ->
                after(
                    action = action,
                    key = 0,
                    now = now,
                    targets = targets,
                )
            }
        }
    }

    // Both the press and the release belong to the alarm, so that neither changes the volume or turns a page.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val isSideKey = keyCode in sideKeys
        if (isSideKey && event?.repeatCount == 0) pressSideButton(keyCode)
        return isSideKey || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
        keyCode in sideKeys || super.onKeyUp(keyCode, event)

    private fun pressSideButton(keyCode: Int) {
        val pressedAt = SystemClock.elapsedRealtime()
        val captured = clock.engine.ringing
        lifecycleScope.launch {
            val settings = clock.settings.settings.catch { emit(Settings()) }.first()
            val buttons = settings.sideButtons
            if (buttons == SideButtons.Volume) {
                changeVolume(keyCode)
            } else {
                val ringing = captured ?: clock.engine.schedule.first().ringingAt(pressedAt)
                val isSnooze = buttons == SideButtons.Snooze && ringing.alarms.isNotEmpty()
                act(if (isSnooze) RingAction.Snooze else RingAction.Stop, ringing.targets)
            }
        }
    }

    private fun changeVolume(keyCode: Int) {
        if (keyCode !in volumeKeys) return
        val isLouder = keyCode == KeyEvent.KEYCODE_VOLUME_UP
        getSystemService(AudioManager::class.java)?.adjustStreamVolume(
            AudioManager.STREAM_ALARM,
            if (isLouder) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI,
        )
    }
}
