package me.haroldmartin.risoclock

import java.time.ZonedDateTime
import java.util.Locale
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.settings.SettingsModel
import me.haroldmartin.risoclock.settings.SettingsState
import me.haroldmartin.risoclock.world.Cities

/** Settings as they are once the app has started for the first time. */
internal val start = Settings(home = "Europe/Paris")

internal val sampleState = AppState(
    settings = SettingsState(start),
    schedule = Schedule(),
    cities = Cities(all = emptyList(), zones = emptyMap(), locale = Locale.ENGLISH),
    now = ZonedDateTime.parse("2026-12-31T14:32:00+01:00[Europe/Paris]"),
    text = TimeText(locale = Locale.ENGLISH, is24Hour = true),
)

internal fun actionsOf(model: SettingsModel) = object : AppActions {
    override fun edit(edit: Settings.() -> Settings) = model.update(edit)

    override fun retry() = model.retry()

    override fun change(edit: Schedule.(Moment) -> Schedule) = Unit
}
