@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.alarm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoEmptyState
import me.haroldmartin.riso.RisoLayoutMode
import me.haroldmartin.riso.RisoPane
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoUndoBar
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.DiscButton
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.isShortWindow
import me.haroldmartin.risoclock.look.mainDisc
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.CityClock
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.schedule.time
import me.haroldmartin.risoclock.world.Cities

/** What the Alarm page shows. [draft] is the alarm in the editor, which is not saved yet. */
internal data class AlarmsState(
    val schedule: Schedule,
    val cities: Cities,
    val draft: Alarm? = null,
    val deleted: Alarm? = null,
    val problem: StoreProblem? = null,
    val isAccessMissing: Boolean = false,
)

internal fun AlarmsState.cityName(city: CityClock): String = cities.find(city.id)?.name ?: city.zone

internal interface AlarmActions {
    fun add()

    fun edit(alarm: Alarm)

    fun switch(id: Int, isEnabled: Boolean)

    fun skip(id: Int, isSkipping: Boolean)

    fun endSnooze(id: Int)

    fun undoDelete()

    fun openAccess()

    fun acceptLoss()

    fun retry()
}

private val twoPanes = 840.dp

/** The Alarm tab: the list, with the editor beside it when there is room and in its place when there isn't. */
@Composable
internal fun AlarmPage(
    state: AlarmsState,
    page: PageContext,
    actions: AlarmActions,
    editor: EditorActions,
    topBar: @Composable () -> Unit,
) {
    BoxWithConstraints {
        val isWide = maxWidth >= twoPanes
        val isEditing = state.draft != null
        RisoScaffold(
            layoutMode = if (isWide) RisoLayoutMode.TwoPane else RisoLayoutMode.SinglePane,
            activePane = if (isEditing) RisoPane.Secondary else RisoPane.Primary,
            scrollPanes = false,
            topBar = topBar.takeIf { isWide || !isEditing },
            bottomBar = {
                state.deleted?.let { alarm ->
                    RisoUndoBar(
                        message = stringResource(R.string.alarm_deleted, page.text.time(alarm.time)),
                        onUndo = actions::undoDelete,
                    )
                }
            },
            primaryPane = { ListPane(state = state, page = page, actions = actions) },
            secondaryPane = {
                if (state.draft == null) {
                    RisoEmptyState(message = stringResource(R.string.choose_alarm))
                } else {
                    // Another alarm starts at the top again.
                    key(state.draft.id) {
                        AlarmEditor(
                            draft = state.draft,
                            cityName = state.draft.city?.let { state.cityName(it) },
                            page = page,
                            actions = editor,
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun ListPane(state: AlarmsState, page: PageContext, actions: AlarmActions) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f)) { AlarmList(state = state, page = page, actions = actions) }
        // An empty list has a button of its own, and a short window has one in its top bar.
        if (state.schedule.alarms.isNotEmpty() && !isShortWindow()) {
            DiscButton(
                icon = R.drawable.ic_plus,
                text = stringResource(R.string.add_alarm),
                onClick = actions::add,
                disc = mainDisc(),
            )
        }
    }
}
