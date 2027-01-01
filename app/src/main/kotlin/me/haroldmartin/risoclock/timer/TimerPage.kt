@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.timer

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoLink
import me.haroldmartin.riso.RisoPickerAction
import me.haroldmartin.riso.RisoPickerDialog
import me.haroldmartin.riso.RisoTextField
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.DiscButton
import me.haroldmartin.risoclock.look.FittedText
import me.haroldmartin.risoclock.look.LineIcon
import me.haroldmartin.risoclock.look.Page
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TickRing
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.isLowWindow
import me.haroldmartin.risoclock.look.isShortWindow
import me.haroldmartin.risoclock.look.lengthOf
import me.haroldmartin.risoclock.look.mainDisc
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Timer
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.hasWallTime

/** What the Timer page shows at one moment. */
internal data class TimersState(
    val timers: List<Timer>,
    val quickLengths: List<Long>,
    val now: Moment,
    val isAdding: Boolean = false,
    val isReady: Boolean = true,
)

internal interface TimerActions {
    fun add()

    fun start(id: Int)

    fun pause(id: Int)

    fun reset(id: Int)

    fun addMinute(id: Int)

    fun rename(id: Int, label: String)

    fun delete(id: Int)
}

private val cardWidth = 300.dp
private const val LARGE_TEXT = 1.4f

/** The Timer tab: the keypad while there is nothing to show or one is added, and otherwise a card for each timer. */
@Composable
internal fun TimerPage(
    state: TimersState,
    page: PageContext,
    actions: TimerActions,
    onStart: (Long) -> Unit,
    topBar: @Composable () -> Unit,
) {
    val isKeypad = state.timers.isEmpty() || state.isAdding
    val addTimer = @Composable { AddTimer(actions) }
    Page(topBar = topBar, paging = page.paging, bottomBar = addTimer.takeUnless { isKeypad || isShortWindow() }) {
        if (isKeypad) {
            var entry by rememberSaveable { mutableStateOf("") }
            Keypad(
                entry = entry,
                quickLengths = state.quickLengths,
                onEntry = { entry = it },
                onStart = onStart.takeIf { state.isReady },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        } else {
            Cards(timers = state.timers, now = state.now, text = page.text, actions = actions)
        }
    }
}

@Composable
private fun Cards(timers: List<Timer>, now: Moment, text: TimeText, actions: TimerActions) {
    BoxWithConstraints {
        val columns = (maxWidth / cardWidth).toInt().coerceIn(1..timers.size.coerceAtMost(3))
        Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
            timers.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
                    row.forEach { timer ->
                        TimerCard(
                            timer = timer,
                            now = now,
                            text = text,
                            actions = actions,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AddTimer(actions: TimerActions) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        DiscButton(
            icon = R.drawable.ic_plus,
            text = stringResource(R.string.add_timer),
            onClick = actions::add,
            disc = mainDisc(),
        )
    }
}

// Beside its ring on a phone, below it on a wider screen or with large text.
@Composable
private fun TimerCard(
    timer: Timer,
    now: Moment,
    text: TimeText,
    actions: TimerActions,
    modifier: Modifier = Modifier,
) {
    val isLow = isLowWindow() && LocalDensity.current.fontScale < LARGE_TEXT
    Box(
        modifier
            .border(RisoTheme.borders.standard, RisoTheme.colors.outline, RisoTheme.shapes.surface)
            .padding(RisoTheme.spacing.medium),
    ) {
        if (isLow) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimerRing(timer = timer, now = now, text = text, isLow = true, modifier = Modifier.size(144.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small)) {
                    CardHeader(timer = timer, actions = actions)
                    CardButtons(timer = timer, actions = actions)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium),
            ) {
                CardHeader(timer = timer, actions = actions)
                TimerRing(
                    timer = timer,
                    now = now,
                    text = text,
                    isLow = false,
                    modifier = Modifier.widthIn(max = 260.dp).aspectRatio(1f),
                )
                CardButtons(timer = timer, actions = actions)
            }
        }
    }
}

@Composable
private fun TimerRing(timer: Timer, now: Moment, text: TimeText, isLow: Boolean, modifier: Modifier = Modifier) {
    val largest = if (isLow) 36.sp else 56.sp
    TickRing(inked = timer.ticks(now), modifier = modifier) {
        Column(Modifier.padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FittedText(
                text = timer.face(now),
                style = digitStyle(largest).copy(textAlign = TextAlign.Center),
                largest = largest,
            )
            timer.note(text = text, now = now)?.let { note ->
                FittedText(
                    text = note,
                    style = RisoTheme.typography.supporting,
                    largest = 14.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Timer.face(now: Moment): String = when (state) {
    is TimerState.Paused -> clockText(state.left)

    is TimerState.Ringing, is TimerState.Unanswered -> clockText(0)

    is TimerState.Running -> when (val left = timeLeft(now)) {
        is TimeLeft.Seconds -> left.seconds.toString()
        is TimeLeft.Minutes -> lengthOf(left.minutes)
    }
}

@Composable
private fun Timer.note(text: TimeText, now: Moment): String? = when (state) {
    is TimerState.Paused -> null
    is TimerState.Running -> stringResource(R.string.ends_at, text.time(millis = state.end.wall, zone = now.zone))
    is TimerState.Ringing -> stringResource(R.string.timer_done)
    is TimerState.Unanswered -> if (hasWallTime(state.end)) {
        stringResource(R.string.ended_at, text.time(millis = state.end, zone = now.zone))
    } else {
        stringResource(R.string.timer_done)
    }
}

@Composable
private fun CardHeader(timer: Timer, actions: TimerActions) {
    var isNaming by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            RisoLink(
                text = timer.label.ifEmpty { stringResource(R.string.add_label) },
                onClick = { isNaming = true },
            )
        }
        RisoIconButton(
            onClick = { actions.delete(timer.id) },
            contentDescription = stringResource(R.string.delete_timer),
        ) { RisoGlyph(RisoGlyphKind.Close) }
    }
    if (isNaming) {
        LabelDialog(
            label = timer.label,
            onSave = { label ->
                actions.rename(id = timer.id, label = label)
                isNaming = false
            },
            onDismiss = { isNaming = false },
        )
    }
}

@Composable
private fun LabelDialog(label: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(label) }
    RisoPickerDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.label),
        primaryPane = {
            RisoTextField(value = draft, onValueChange = { draft = it }, lineLimits = TextFieldLineLimits.SingleLine)
        },
        dismiss = RisoPickerAction(label = stringResource(R.string.cancel), onClick = onDismiss),
        confirm = RisoPickerAction(label = stringResource(R.string.save), onClick = { onSave(draft.trim()) }),
    )
}

@Composable
private fun CardButtons(timer: Timer, actions: TimerActions) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
    ) {
        when (timer.state) {
            is TimerState.Running -> {
                CardButton(icon = R.drawable.ic_pause, label = R.string.pause) { actions.pause(timer.id) }
                RisoButton(onClick = { actions.addMinute(timer.id) }) { Text(stringResource(R.string.add_minute)) }
            }

            is TimerState.Paused -> {
                CardButton(icon = R.drawable.ic_play, label = R.string.start) { actions.start(timer.id) }
                if (timer.state.left != timer.length) {
                    CardButton(icon = R.drawable.ic_reset, label = R.string.reset) { actions.reset(timer.id) }
                }
                RisoButton(onClick = { actions.addMinute(timer.id) }) { Text(stringResource(R.string.add_minute)) }
            }

            is TimerState.Ringing, is TimerState.Unanswered -> {
                CardButton(icon = R.drawable.ic_stop, label = R.string.stop) { actions.reset(timer.id) }
                RisoButton(onClick = { actions.addMinute(timer.id) }) { Text(stringResource(R.string.add_minute)) }
            }
        }
    }
}

@Composable
internal fun CardButton(icon: Int, label: Int, onClick: () -> Unit) {
    RisoIconButton(onClick = onClick, contentDescription = stringResource(label)) { LineIcon(icon) }
}
