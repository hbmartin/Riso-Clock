@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock

import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.ring.Need
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsState
import me.haroldmartin.risoclock.world.Cities
import java.time.ZonedDateTime

/** Everything the pages show. */
internal data class AppState(
    val settings: SettingsState,
    /** Null until it has been read. */
    val schedule: Schedule?,
    val cities: Cities,
    val now: ZonedDateTime,
    val text: TimeText,
    val problem: StoreProblem? = null,
    val missing: Set<Need> = emptySet(),
)

internal val AppState.page: PageContext
    get() = PageContext(now = now, text = text, paging = RisoPaging(keys = settings.settings.isHardwarePagingEnabled))

/** Everything the pages can change. */
internal interface AppActions {
    fun edit(edit: Settings.() -> Settings)

    /** Reads or saves the settings again after that failed. */
    fun retry()

    fun change(edit: Schedule.(Moment) -> Schedule)
}

/** Moves between pages. */
internal interface Navigator {
    fun open(route: Route)

    fun back()

    /** Opens the page about permissions if any are missing, but only the first time. */
    fun explainAccess()
}
