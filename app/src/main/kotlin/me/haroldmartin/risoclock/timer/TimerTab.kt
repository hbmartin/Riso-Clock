package me.haroldmartin.risoclock.timer

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.AddIcon
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.look.isShortWindow
import me.haroldmartin.risoclock.look.rememberBeat
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.quickLengths
import me.haroldmartin.risoclock.schedule.withMinuteAdded
import me.haroldmartin.risoclock.schedule.withNewTimer
import me.haroldmartin.risoclock.schedule.withTimerLabel
import me.haroldmartin.risoclock.schedule.withTimerPaused
import me.haroldmartin.risoclock.schedule.withTimerReset
import me.haroldmartin.risoclock.schedule.withTimerStarted
import me.haroldmartin.risoclock.schedule.withoutTimer
import me.haroldmartin.risoclock.settings.Tab

@Composable
internal fun TimerTab(
    schedule: Schedule?,
    page: PageContext,
    actions: AppActions,
    navigator: Navigator,
) {
    // Keep the keypad open across a read retry, even if it brings back other timers.
    var isAdding by rememberSaveable { mutableStateOf(schedule == null) }
    val timers = schedule?.timers.orEmpty()
    val isKeypadOver = isAdding && timers.isNotEmpty()
    BackHandler(enabled = isKeypadOver) { isAdding = false }
    TimerPage(
        state = TimersState(
            timers = timers,
            quickLengths = schedule?.quickLengths.orEmpty(),
            isAdding = isAdding,
            isReady = schedule != null,
            now = rememberBeat(timers) { now -> nextChange(now) },
        ),
        page = page,
        actions = object : TimerActions by AppTimerActions(actions) {
            override fun add() {
                isAdding = true
            }
        },
        onStart = { length ->
            actions.change { now -> withNewTimer(length = length, now = now) }
            isAdding = false
            navigator.explainAccess()
        },
        topBar = {
            TabBar(tab = Tab.Timer, navigator = navigator) {
                if (isKeypadOver) {
                    RisoButton(onClick = { isAdding = false }) { Text(stringResource(R.string.cancel)) }
                } else if (timers.isNotEmpty() && isShortWindow()) {
                    AddIcon(text = stringResource(R.string.add_timer), onClick = { isAdding = true })
                }
            }
        },
    )
}

private class AppTimerActions(private val actions: AppActions) : TimerActions {
    // The page itself opens the keypad.
    override fun add() = Unit

    override fun start(id: Int) = actions.change { now -> withTimerStarted(id = id, now = now) }

    override fun pause(id: Int) = actions.change { now -> withTimerPaused(id = id, now = now) }

    override fun reset(id: Int) = actions.change { withTimerReset(id) }

    override fun addMinute(id: Int) = actions.change { now -> withMinuteAdded(id = id, now = now) }

    override fun rename(id: Int, label: String) = actions.change { withTimerLabel(id = id, label = label) }

    override fun delete(id: Int) = actions.change { withoutTimer(id) }
}
