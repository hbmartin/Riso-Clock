package me.haroldmartin.risoclock.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoButtonEmphasis
import me.haroldmartin.riso.RisoDatePicker
import me.haroldmartin.riso.RisoPagedScroll
import me.haroldmartin.riso.RisoPickerAction
import me.haroldmartin.riso.RisoPickerDialog
import me.haroldmartin.riso.RisoSelectField
import me.haroldmartin.riso.RisoStepper
import me.haroldmartin.riso.RisoSwitchRow
import me.haroldmartin.riso.RisoTextField
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTimePicker
import me.haroldmartin.riso.RisoToggleButton
import me.haroldmartin.riso.RisoValueRow
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.sameScheduleAs
import me.haroldmartin.risoclock.schedule.time
import me.haroldmartin.risoclock.schedule.withUpcomingDate
import me.haroldmartin.risoclock.schedule.zoneOr
import java.time.LocalDate
import java.time.format.TextStyle

private const val MINUTES_PER_HOUR = 60
internal val fadeChoices = listOf(0, 15, 30, 60, 120, 300)
internal const val SNOOZE_STEP = 5
internal val snoozeRange = SNOOZE_STEP..60

internal interface EditorActions {
    val isReady: Boolean

    fun change(alarm: Alarm)

    fun save()

    fun cancel()

    fun delete()

    fun chooseSound()

    fun chooseCity()
}

/** Every choice for one alarm. Nothing reaches the schedule until Save. */
@Composable
internal fun AlarmEditor(
    draft: Alarm,
    saved: Alarm?,
    cityName: String?,
    page: PageContext,
    actions: EditorActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
        // Save and Cancel stay in reach on every page of the form.
        EditorHeader(isNew = draft.id == 0, actions = actions)
        RisoPagedScroll(paging = page.paging, modifier = Modifier.weight(1f)) {
            Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large)) {
                Form(draft = draft, saved = saved, cityName = cityName, page = page, actions = actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.Form(
    draft: Alarm,
    saved: Alarm?,
    cityName: String?,
    page: PageContext,
    actions: EditorActions,
) {
    RisoTimePicker(
        time = draft.time,
        onTimeChange = { time ->
            actions.change(draft.copy(minuteOfDay = time.hour * MINUTES_PER_HOUR + time.minute))
        },
        is24Hour = page.text.is24Hour,
        paging = page.paging,
    )
    Weekdays(draft = draft, text = page.text, onChange = actions::change)
    if (draft.weekdays.isEmpty()) {
        DateRow(draft = draft, saved = saved, page = page, onChange = actions::change)
    }
    RisoTextField(
        value = draft.label,
        onValueChange = { label -> actions.change(draft.copy(label = label)) },
        label = stringResource(R.string.label),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    SoundChoices(draft = draft, actions = actions)
    CityRow(draft = draft, cityName = cityName, actions = actions)
    if (draft.id != 0) {
        RisoButton(onClick = actions::delete, enabled = actions.isReady) {
            Text(stringResource(R.string.delete_alarm))
        }
    }
}

@Composable
private fun EditorHeader(isNew: Boolean, actions: EditorActions) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(if (isNew) R.string.new_alarm else R.string.edit_alarm),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = RisoTheme.typography.title,
        )
        RisoButton(onClick = actions::cancel) { Text(stringResource(R.string.cancel)) }
        RisoButton(onClick = actions::save, enabled = actions.isReady, emphasis = RisoButtonEmphasis.Strong) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun Weekdays(draft: Alarm, text: TimeText, onChange: (Alarm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small)) {
        Text(stringResource(R.string.repeat), style = RisoTheme.typography.label)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        ) {
            weekOf(text.locale).forEach { day ->
                val fullName = day.getDisplayName(TextStyle.FULL_STANDALONE, text.locale)
                RisoToggleButton(
                    checked = day in draft.weekdays,
                    onCheckedChange = { isOn ->
                        onChange(draft.copy(weekdays = if (isOn) draft.weekdays + day else draft.weekdays - day))
                    },
                    modifier = Modifier.semantics { contentDescription = fullName },
                ) { Text(day.short(text.locale)) }
            }
        }
    }
}

@Composable
private fun DateRow(draft: Alarm, saved: Alarm?, page: PageContext, onChange: (Alarm) -> Unit) {
    val (device, text, paging) = page
    val now = device.withZoneSameInstant(draft.zoneOr(device.zone))
    var isPicking by rememberSaveable { mutableStateOf(false) }
    // Preview what Save will do without changing the draft if the user moves the time back again.
    val preview = if (saved?.sameScheduleAs(draft) == true) draft else draft.withUpcomingDate(now.toMoment())
    val date = preview.date?.let(LocalDate::ofEpochDay) ?: now.toLocalDate()
    RisoValueRow(
        label = stringResource(R.string.date),
        value = dayName(day = date, now = now, text = text),
        onClick = { isPicking = true },
    )
    if (isPicking) {
        RisoPickerDialog(
            onDismissRequest = { isPicking = false },
            title = stringResource(R.string.date),
            primaryPane = {
                RisoDatePicker(
                    date = date.coerceAtLeast(now.toLocalDate()),
                    onDateChange = { day ->
                        onChange(draft.copy(date = day.toEpochDay()))
                        isPicking = false
                    },
                    today = now.toLocalDate(),
                    minDate = now.toLocalDate(),
                    paging = paging,
                )
            },
            dismiss = RisoPickerAction(label = stringResource(R.string.cancel), onClick = { isPicking = false }),
            paging = paging,
        )
    }
}

@Composable
private fun SoundChoices(draft: Alarm, actions: EditorActions) {
    RisoValueRow(
        label = stringResource(R.string.sound),
        value = draft.sound.title(),
        onClick = actions::chooseSound,
    )
    RisoSelectField(
        options = fadeChoices,
        selected = draft.fadeSeconds,
        onSelectionChange = { seconds -> actions.change(draft.copy(fadeSeconds = seconds)) },
        label = stringResource(R.string.fade_in),
        optionLabel = { seconds -> fadeText(seconds) },
    )
    RisoSwitchRow(
        checked = draft.isVibrating,
        onCheckedChange = { isVibrating -> actions.change(draft.copy(isVibrating = isVibrating)) },
    ) { Text(stringResource(R.string.vibrate)) }
    SnoozeStepper(minutes = draft.snoozeMinutes) { minutes -> actions.change(draft.copy(snoozeMinutes = minutes)) }
}

@Composable
internal fun SnoozeStepper(minutes: Int, onChange: (Int) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val unit = stringResource(R.string.length_minutes)
    RisoStepper(
        value = minutes,
        onValueChange = onChange,
        valueRange = snoozeRange,
        step = SNOOZE_STEP,
        label = stringResource(R.string.snooze_length),
        valueFormatter = { value -> unit.format(locale, value) },
    )
}

@Composable
private fun CityRow(draft: Alarm, cityName: String?, actions: EditorActions) {
    RisoValueRow(
        label = stringResource(R.string.follows_clock),
        value = cityName ?: stringResource(R.string.this_device),
        onClick = actions::chooseCity,
    )
    if (cityName != null) {
        Row {
            RisoButton(onClick = { actions.change(draft.copy(city = null)) }) {
                Text(stringResource(R.string.follow_this_device))
            }
        }
    }
}
