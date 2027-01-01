package me.haroldmartin.risoclock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.haroldmartin.risoclock.alarm.pruneSounds
import me.haroldmartin.risoclock.look.palette
import me.haroldmartin.risoclock.look.rememberNow
import me.haroldmartin.risoclock.look.rememberTimeText
import me.haroldmartin.risoclock.ring.READ_MISSED
import me.haroldmartin.risoclock.ring.RingActivity
import me.haroldmartin.risoclock.ring.rememberMissingNeeds
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.isRinging
import me.haroldmartin.risoclock.schedule.withMissedRead
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsModel
import me.haroldmartin.risoclock.world.Cities
import me.haroldmartin.risoclock.world.readCities
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Puts right what the app missed while it was away, and shows what a permission given just now allows.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { clock.engine.catchUp() } }
        if (savedInstanceState == null) {
            // Only now is no page left that could bring back a deleted alarm and its sound.
            lifecycleScope.launch { tidySounds() }
            follow(intent)
        }
        addOnNewIntentListener(::follow)
        setContent {
            val model = viewModel { SettingsModel(clock.settings) }
            Content(model)
        }
    }

    private fun follow(intent: Intent) {
        if (intent.component?.className == READ_MISSED) {
            val id = intent.data?.pathSegments?.firstOrNull()?.toIntOrNull() ?: return
            val due = intent.data?.lastPathSegment?.toLongOrNull() ?: return
            lifecycleScope.launch { clock.engine.change { withMissedRead(id, due) } }
        }
    }

    private suspend fun tidySounds() {
        val settings = clock.settings.settings.catch { emit(Settings()) }
        val schedule = clock.engine.schedule.first()
        pruneSounds(used = schedule.alarms.map(Alarm::sound).toSet() + settings.first().timerSound)
    }

    @Composable
    private fun Content(model: SettingsModel) {
        val settings by model.state.collectAsStateWithLifecycle()
        val schedule by clock.engine.schedule.collectAsStateWithLifecycle(initialValue = null)
        val problem by clock.engine.problem.collectAsStateWithLifecycle()
        val colors = settings.settings.theme.palette()
        SideEffect {
            window.setBackgroundDrawable(colors.background.toArgb().toDrawable())
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.isAppearanceLightStatusBars = colors.background == Color.White
            bars.isAppearanceLightNavigationBars = colors.background == Color.White
        }
        ShowRinging(isRinging = schedule?.isRinging == true)
        App(
            state = AppState(
                settings = settings,
                schedule = schedule,
                cities = rememberCities(),
                now = rememberNow(),
                text = rememberTimeText(),
                problem = problem,
                missing = rememberMissingNeeds(),
            ),
            actions = remember(model) { actionsOf(model) },
        )
    }

    private fun actionsOf(model: SettingsModel) = object : AppActions {
        override fun edit(edit: Settings.() -> Settings) = model.update(edit)

        override fun retry() = model.retry()

        override fun change(edit: Schedule.(Moment) -> Schedule) {
            lifecycleScope.launch { clock.engine.change(edit) }
        }
    }

    // Something that rings must be answered before anything else.
    @Composable
    private fun ShowRinging(isRinging: Boolean) {
        LifecycleResumeEffect(isRinging) {
            if (isRinging) startActivity(Intent(this@MainActivity, RingActivity::class.java))
            onPauseOrDispose {}
        }
    }
}

@Composable
private fun rememberCities(): Cities {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    return remember(resources, configuration) { resources.readCities() }
}
