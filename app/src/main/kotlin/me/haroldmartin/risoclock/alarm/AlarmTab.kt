@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.alarm

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.AppState
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.Route
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.page
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.CityClock
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.withAlarm
import me.haroldmartin.risoclock.schedule.withRestored
import me.haroldmartin.risoclock.schedule.withSkipped
import me.haroldmartin.risoclock.schedule.withSnoozeEnded
import me.haroldmartin.risoclock.schedule.withSwitched
import me.haroldmartin.risoclock.schedule.withoutAlarm
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.Tab
import me.haroldmartin.risoclock.world.PickCityPage
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal enum class AlarmChoice { Sound, City }

/** What the user is in the middle of on the Alarm page. */
@Serializable
internal data class AlarmEditing(
    val draft: Alarm? = null,
    val deleted: Alarm? = null,
    val choosing: AlarmChoice? = null,
)

/** Holds the alarm that is being edited. It outlives a turn of the device and a look at another tab. */
@Stable
internal class AlarmDesk(initial: AlarmEditing = AlarmEditing()) {
    var editing by mutableStateOf(initial)

    fun change(alarm: Alarm) {
        editing = editing.copy(draft = alarm)
    }

    fun choose(choice: AlarmChoice?) {
        editing = editing.copy(choosing = choice)
    }

    fun close() {
        editing = AlarmEditing()
    }

    companion object {
        val Saver = Saver<AlarmDesk, String>(
            save = { desk -> Json.encodeToString(desk.editing) },
            restore = { saved ->
                try {
                    AlarmDesk(Json.decodeFromString<AlarmEditing>(saved))
                } catch (_: SerializationException) {
                    AlarmDesk()
                }
            },
        )
    }
}

private const val SEVEN_O_CLOCK = 7 * 60

private fun Settings.newAlarm() =
    Alarm(minuteOfDay = SEVEN_O_CLOCK, snoozeMinutes = snoozeMinutes, fadeSeconds = fadeSeconds)

@Composable
internal fun AlarmTab(state: AppState, actions: AppActions, desk: AlarmDesk, navigator: Navigator) {
    val editing = desk.editing
    BackHandler(enabled = editing.draft != null, onBack = desk::close)
    BackHandler(enabled = editing.choosing != null) { desk.choose(null) }
    if (editing.draft != null && editing.choosing != null) {
        ChoicePage(draft = editing.draft, choice = editing.choosing, state = state, desk = desk)
    } else {
        val list = ListActions(state = state, actions = actions, desk = desk, navigator = navigator)
        AlarmPage(
            state = AlarmsState(
                schedule = state.schedule ?: Schedule(),
                cities = state.cities,
                draft = editing.draft,
                deleted = editing.deleted,
                isAccessMissing = state.missing.isNotEmpty(),
            ),
            page = state.page,
            actions = list,
            editor = DraftActions(
                actions = actions,
                desk = desk,
                navigator = navigator,
                isReady = state.schedule != null,
            ),
            topBar = {
                TabBar(tab = Tab.Alarm, navigator = navigator) {
                    RisoIconButton(onClick = list::add, contentDescription = stringResource(R.string.add_alarm)) {
                        RisoGlyph(RisoGlyphKind.Plus)
                    }
                }
            },
        )
    }
}

@Composable
private fun ChoicePage(draft: Alarm, choice: AlarmChoice, state: AppState, desk: AlarmDesk) {
    val close = { desk.choose(null) }
    when (choice) {
        AlarmChoice.Sound -> SoundPage(
            selected = draft.sound,
            bundled = R.raw.fallback_alarm,
            paging = state.page.paging,
            onPick = { sound -> desk.change(draft.copy(sound = sound)) },
            onBack = close,
        )

        AlarmChoice.City -> state.page.PickCityPage(
            title = stringResource(R.string.follows_clock),
            cities = state.cities.all,
            selected = draft.city?.let { state.cities.find(it.id) },
            onPick = { city ->
                desk.change(draft.copy(city = CityClock(id = city.id, zone = city.zoneId)))
                close()
            },
            onBack = close,
        )
    }
}

private class ListActions(
    private val state: AppState,
    private val actions: AppActions,
    private val desk: AlarmDesk,
    private val navigator: Navigator,
) : AlarmActions {
    override fun add() {
        desk.editing = AlarmEditing(draft = state.settings.settings.newAlarm())
    }

    override fun edit(alarm: Alarm) {
        desk.editing = AlarmEditing(draft = alarm)
    }

    override fun switch(id: Int, isEnabled: Boolean) =
        actions.change { now -> withSwitched(id = id, isEnabled = isEnabled, now = now) }

    override fun skip(id: Int, isSkipping: Boolean) =
        actions.change { now -> withSkipped(id = id, isSkipping = isSkipping, now = now) }

    override fun endSnooze(id: Int, until: String) = actions.change { withSnoozeEnded(id, until) }

    override fun undoDelete() {
        val alarm = desk.editing.deleted
        if (alarm != null) actions.change { now -> withRestored(alarm = alarm, now = now) }
        desk.close()
    }

    override fun openAccess() = navigator.open(Route.Access)

    override fun acceptLoss() = actions.change { copy(hasLostData = false) }
}

private class DraftActions(
    override val isReady: Boolean,
    private val actions: AppActions,
    private val desk: AlarmDesk,
    private val navigator: Navigator,
) : EditorActions {
    override fun change(alarm: Alarm) = desk.change(alarm)

    override fun save() {
        val draft = desk.editing.draft
        if (draft != null) {
            actions.change { now -> withAlarm(alarm = draft.copy(label = draft.label.trim()), now = now) }
        }
        desk.close()
        navigator.explainAccess()
    }

    override fun cancel() = desk.close()

    override fun delete() {
        val draft = desk.editing.draft
        if (draft != null) actions.change { withoutAlarm(draft.id) }
        desk.editing = AlarmEditing(deleted = draft)
    }

    override fun chooseSound() = desk.choose(AlarmChoice.Sound)

    override fun chooseCity() = desk.choose(AlarmChoice.City)
}
