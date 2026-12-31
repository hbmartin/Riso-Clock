package me.haroldmartin.risoclock.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoBanner
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoEmptyState
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoLink
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoClickable
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.PagedList
import me.haroldmartin.risoclock.look.PillSwitch
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.digits
import me.haroldmartin.risoclock.look.half
import me.haroldmartin.risoclock.look.shortDay
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.schedule.next
import me.haroldmartin.risoclock.schedule.snoozedUntil
import me.haroldmartin.risoclock.schedule.time
import me.haroldmartin.risoclock.schedule.withPastSkipDropped
import java.time.LocalDate

// Room for the focus ring around text that has no outline.
private val textInset = 6.dp

/** A line of the Alarm page: a warning, the news when there are no alarms, or an alarm. */
private sealed interface Line {
    data class Warning(val kind: Warnings) : Line

    data object Empty : Line

    data class Item(val alarm: Alarm) : Line
}

private enum class Warnings { Access, LostData, CannotRead, CannotSave }

private fun AlarmsState.lines(): List<Line> {
    val warnings = listOfNotNull(
        Warnings.LostData.takeIf { schedule.hasLostData },
        when (problem) {
            StoreProblem.CannotRead -> Warnings.CannotRead
            StoreProblem.CannotSave -> Warnings.CannotSave
            null -> null
        },
        Warnings.Access.takeIf { isAccessMissing && schedule.alarms.any(Alarm::isEnabled) },
    )
    val alarms = schedule.alarms.sortedBy(Alarm::minuteOfDay).map(Line::Item)
    return warnings.map(Line::Warning) + alarms.ifEmpty { listOf(Line.Empty) }
}

@Composable
internal fun AlarmList(
    state: AlarmsState,
    page: PageContext,
    actions: AlarmActions,
) {
    PagedList(
        items = state.lines(),
        itemKey = { line ->
            when (line) {
                is Line.Warning -> line.kind.name
                is Line.Item -> line.alarm.id
                Line.Empty -> "empty"
            }
        },
        paging = page.paging,
    ) { line ->
        when (line) {
            is Line.Warning -> Warning(kind = line.kind, actions = actions)
            is Line.Item -> AlarmRow(alarm = line.alarm, state = state, page = page, actions = actions)
            Line.Empty -> NoAlarms(onAdd = actions::add)
        }
    }
}

@Composable
private fun NoAlarms(onAdd: () -> Unit) {
    RisoEmptyState(
        message = stringResource(R.string.no_alarms),
        action = { RisoButton(onClick = onAdd) { Text(stringResource(R.string.add_alarm)) } },
    )
}

@Composable
private fun Warning(kind: Warnings, actions: AlarmActions) {
    val message = when (kind) {
        Warnings.Access -> R.string.access_warning
        Warnings.LostData -> R.string.lost_alarms
        Warnings.CannotRead -> R.string.cannot_read_alarms
        Warnings.CannotSave -> R.string.cannot_save_alarms
    }
    val (label, action) = when (kind) {
        Warnings.Access -> R.string.fix to actions::openAccess
        Warnings.LostData -> R.string.ok to actions::acceptLoss
        Warnings.CannotRead, Warnings.CannotSave -> R.string.retry to actions::retry
    }
    RisoBanner(
        message = stringResource(message),
        modifier = Modifier.padding(bottom = RisoTheme.spacing.medium),
        glyph = RisoGlyphKind.Error,
    ) { RisoButton(onClick = action) { Text(stringResource(label)) } }
}

@Composable
private fun AlarmRow(alarm: Alarm, state: AlarmsState, page: PageContext, actions: AlarmActions) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = RisoTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                AlarmFacts(
                    alarm = alarm,
                    cityName = alarm.city?.let { state.cityName(it) },
                    page = page,
                    onClick = { actions.edit(alarm) },
                )
                AlarmPlan(alarm = alarm, state = state, page = page, actions = actions)
            }
            val switchLabel = stringResource(R.string.alarm_at, page.text.time(alarm.time))
            PillSwitch(
                isOn = alarm.isEnabled,
                onChange = { isEnabled -> actions.switch(id = alarm.id, isEnabled = isEnabled) },
                modifier = Modifier.semantics { contentDescription = switchLabel },
            )
        }
        HorizontalDivider(color = RisoTheme.colors.disabled)
    }
}

@Composable
private fun AlarmFacts(alarm: Alarm, cityName: String?, page: PageContext, onClick: () -> Unit) {
    val (now, text) = page
    Column(
        Modifier
            .fillMaxWidth()
            .risoClickable(role = Role.Button, onClickLabel = stringResource(R.string.edit), onClick = onClick)
            .padding(horizontal = textInset)
            .heightIn(min = RisoTheme.layout.minimumTouchTarget),
    ) {
        Row {
            val weight = if (alarm.isEnabled) FontWeight.Normal else FontWeight.Light
            Text(text.digits(alarm.time), Modifier.alignByBaseline(), style = digitStyle(size = 44.sp, weight = weight))
            text.half(alarm.time)?.let { half ->
                Text(half, Modifier.padding(start = 6.dp).alignByBaseline(), style = RisoTheme.typography.label)
            }
        }
        val inCity = cityName?.let { stringResource(R.string.in_city, it) }
        Text(
            listOfNotNull(alarm.days(now = now, text = text), inCity, alarm.label.ifEmpty { null }).joinToString(" · "),
            style = RisoTheme.typography.body,
        )
    }
}

// What happens next when it isn't what the days say: a snooze, or a day that is skipped.
@Composable
private fun AlarmPlan(alarm: Alarm, state: AlarmsState, page: PageContext, actions: AlarmActions) {
    val (now, text) = page
    val snooze = state.schedule.rings.find { it.alarmId == alarm.id }?.snoozedUntil
    val next = if (alarm.weekdays.isEmpty()) null else alarm.next(now.toMoment())
    val skipped = alarm.withPastSkipDropped(now.toMoment()).skipped
    when {
        snooze != null -> Plan(
            text = stringResource(R.string.snoozed_until, text.time(millis = snooze.wall, zone = now.zone)),
            action = stringResource(R.string.stop),
            onClick = { actions.endSnooze(alarm.id) },
        )

        next != null && skipped != null -> Plan(
            text = stringResource(R.string.skipping, text.shortDay(LocalDate.ofEpochDay(skipped))),
            action = stringResource(R.string.undo_skip),
            onClick = { actions.skip(id = alarm.id, isSkipping = false) },
        )

        next != null -> RisoLink(
            text = stringResource(R.string.skip_next, dayName(day = next.toLocalDate(), now = now, text = text)),
            onClick = { actions.skip(id = alarm.id, isSkipping = true) },
        )
    }
}

@Composable
private fun Plan(text: String, action: String, onClick: () -> Unit) {
    FlowRow(
        modifier = Modifier.padding(start = textInset),
        horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text)
        RisoLink(text = action, onClick = onClick)
    }
}
