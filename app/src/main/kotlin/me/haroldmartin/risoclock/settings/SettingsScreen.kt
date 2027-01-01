package me.haroldmartin.risoclock.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoBanner
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoRadioGroup
import me.haroldmartin.riso.RisoSectionHeading
import me.haroldmartin.riso.RisoSelectField
import me.haroldmartin.riso.RisoStepper
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoValueRow
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.Route
import me.haroldmartin.risoclock.alarm.SnoozeStepper
import me.haroldmartin.risoclock.alarm.fadeChoices
import me.haroldmartin.risoclock.alarm.fadeText
import me.haroldmartin.risoclock.alarm.title
import me.haroldmartin.risoclock.look.Band
import me.haroldmartin.risoclock.look.DayShares
import me.haroldmartin.risoclock.look.PillSwitchRow

private val silenceRange = 1..60
private const val SAMPLE_SUNRISE = 0.28f
private const val SAMPLE_SUNSET = 0.76f
private const val SAMPLE_NOW = 0.44f

// An ordinary day, so that the sample looks the same at any hour.
private val sampleDay = DayShares(nights = listOf(0f..SAMPLE_SUNRISE, SAMPLE_SUNSET..1f), now = SAMPLE_NOW)

@Composable
internal fun SettingsScreen(
    state: SettingsState,
    homeName: String,
    onUpdate: (Settings.() -> Settings) -> Unit,
    onRetry: () -> Unit,
    onOpen: (Route) -> Unit,
) {
    // The model serializes writes. Disabling a focused row even briefly drops keyboard focus.
    val hasReadError = state.status == Status.ReadError || state.status == Status.RetryingRead
    val hasWriteError = state.status == Status.WriteError || state.status == Status.RetryingWrite
    val isEnabled = state.status != Status.Loading && !hasReadError
    val settings = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
        if (hasReadError || hasWriteError) {
            RisoBanner(
                message = stringResource(if (hasReadError) R.string.read_error else R.string.write_error),
                glyph = RisoGlyphKind.Error,
            ) { RisoButton(onClick = onRetry) { Text(stringResource(R.string.retry)) } }
        }
        LookSettings(settings = settings, isEnabled = isEnabled, onUpdate = onUpdate)
        RingSettings(settings = settings, isEnabled = isEnabled, onUpdate = onUpdate, onOpen = onOpen)
        RisoSectionHeading(stringResource(R.string.world))
        RisoValueRow(
            label = stringResource(R.string.home),
            value = homeName,
            onClick = { onOpen(Route.Home) },
            enabled = isEnabled,
        )
        RisoSectionHeading(stringResource(R.string.about))
        RisoValueRow(
            label = stringResource(R.string.about_app),
            value = stringResource(R.string.app_name),
            onClick = { onOpen(Route.About) },
        )
    }
}

@Composable
private fun LookSettings(settings: Settings, isEnabled: Boolean, onUpdate: (Settings.() -> Settings) -> Unit) {
    RisoRadioGroup(
        options = ThemeChoice.entries,
        selected = settings.theme,
        onSelectionChange = { choice -> onUpdate { copy(theme = choice) } },
        enabled = isEnabled,
        label = stringResource(R.string.theme),
    ) { choice ->
        val label = when (choice) {
            ThemeChoice.System -> R.string.system
            ThemeChoice.Paper -> R.string.paper
            ThemeChoice.Ink -> R.string.ink
        }
        Text(stringResource(label))
    }
    RisoRadioGroup(
        options = BandChoice.entries,
        selected = settings.band,
        onSelectionChange = { choice -> onUpdate { copy(band = choice) } },
        enabled = isEnabled,
        label = stringResource(R.string.band),
    ) { choice ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.extraSmall)) {
            val label = when (choice) {
                BandChoice.Dials -> R.string.band_dials
                BandChoice.Ruler -> R.string.band_ruler
                BandChoice.SunMoon -> R.string.band_sun_moon
                BandChoice.Daylight -> R.string.band_daylight
                BandChoice.None -> R.string.band_none
            }
            Text(stringResource(label))
            Band(choice = choice, day = sampleDay)
        }
    }
    PillSwitchRow(
        isOn = settings.isHardwarePagingEnabled,
        onChange = { isChecked -> onUpdate { copy(isHardwarePagingEnabled = isChecked) } },
        isEnabled = isEnabled,
    ) { Text(stringResource(R.string.hardware_paging)) }
    Text(stringResource(R.string.paging_hint), style = RisoTheme.typography.supporting)
}

@Composable
private fun RingSettings(
    settings: Settings,
    isEnabled: Boolean,
    onUpdate: (Settings.() -> Settings) -> Unit,
    onOpen: (Route) -> Unit,
) {
    RisoSectionHeading(stringResource(R.string.alarms_and_timers))
    RisoRadioGroup(
        options = SideButtons.entries,
        selected = settings.sideButtons,
        onSelectionChange = { choice -> onUpdate { copy(sideButtons = choice) } },
        enabled = isEnabled,
        label = stringResource(R.string.side_buttons),
    ) { choice ->
        val label = when (choice) {
            SideButtons.Snooze -> R.string.side_snooze
            SideButtons.Stop -> R.string.side_stop
            SideButtons.Volume -> R.string.side_volume
        }
        Text(stringResource(label))
    }
    val minutes = stringResource(R.string.length_minutes)
    val locale = LocalConfiguration.current.locales[0]
    RisoStepper(
        value = settings.silenceMinutes,
        onValueChange = { value -> onUpdate { copy(silenceMinutes = value) } },
        valueRange = silenceRange,
        label = stringResource(R.string.silence_after),
        valueFormatter = { value -> minutes.format(locale, value) },
    )
    Text(stringResource(R.string.new_alarms_start_with), style = RisoTheme.typography.label)
    SnoozeStepper(settings.snoozeMinutes) { value -> onUpdate { copy(snoozeMinutes = value) } }
    RisoSelectField(
        options = fadeChoices,
        selected = settings.fadeSeconds,
        onSelectionChange = { seconds -> onUpdate { copy(fadeSeconds = seconds) } },
        label = stringResource(R.string.fade_in),
        enabled = isEnabled,
        optionLabel = { seconds -> fadeText(seconds) },
    )
    RisoValueRow(
        label = stringResource(R.string.timer_sound),
        value = settings.timerSound.title(),
        onClick = { onOpen(Route.TimerSound) },
        enabled = isEnabled,
    )
    RisoValueRow(
        label = stringResource(R.string.permissions),
        value = "",
        onClick = { onOpen(Route.Access) },
    )
}
