package me.haroldmartin.risoclock.ring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoFocusRing
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.FittedText
import me.haroldmartin.risoclock.look.LineIcon
import me.haroldmartin.risoclock.look.TICKS
import me.haroldmartin.risoclock.look.TickRing
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.day
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.digits
import me.haroldmartin.risoclock.look.half
import me.haroldmartin.risoclock.look.isTabletSized
import me.haroldmartin.risoclock.look.overline
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.RingingNow
import java.time.ZonedDateTime
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOLD_STEPS = 4
private const val STEP_MILLIS = 250L

/** The whole screen while something rings: the time, what it is for, one tap to snooze and a longer hold to stop. */
@Composable
internal fun RingScreen(
    ringing: RingingNow,
    snoozedUntil: Long?,
    now: ZonedDateTime,
    text: TimeText,
    onAction: (RingAction) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(RisoTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(RisoTheme.layout.screenPadding),
        contentAlignment = Alignment.Center,
    ) {
        val heading: @Composable (Modifier) -> Unit = { modifier ->
            Heading(ringing = ringing, now = now, text = text, modifier = modifier)
        }
        val answers: @Composable () -> Unit = {
            Answers(ringing = ringing, onAction = onAction)
            if (ringing.isQuiet && snoozedUntil != null) {
                Text(
                    text = stringResource(R.string.snoozed_until, text.time(millis = snoozedUntil, zone = now.zone)),
                    style = RisoTheme.typography.heading,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (maxWidth > maxHeight) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                heading(Modifier.weight(1f))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium),
                ) { answers() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                heading(Modifier.weight(weight = 1f, fill = false))
                answers()
            }
        }
    }
}

private val RingingNow.isTimer: Boolean get() = alarms.isEmpty() && timers.isNotEmpty()

@Composable
private fun Heading(ringing: RingingNow, now: ZonedDateTime, text: TimeText, modifier: Modifier = Modifier) {
    val labels = (ringing.alarms.map { it.label } + ringing.timers.map { it.label }).filter(String::isNotEmpty)
    val isTablet = isTabletSized()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = text.day(now).uppercase(text.locale),
            style = RisoTheme.typography.overline.copy(fontSize = if (isTablet) 22.sp else 15.sp),
            textAlign = TextAlign.Center,
        )
        FittedText(
            text = text.digits(now),
            style = digitStyle(120.sp).copy(textAlign = TextAlign.Center),
            largest = 320.sp,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        text.half(now)?.let { Text(it, style = RisoTheme.typography.subheading) }
        if (!ringing.isQuiet) {
            val kind = stringResource(if (ringing.isTimer) R.string.timer_done else R.string.alarm)
            FittedText(
                text = labels.distinct().joinToString(" · ").ifEmpty { kind },
                style = RisoTheme.typography.heading.copy(textAlign = TextAlign.Center),
                largest = if (isTablet) 40.sp else 26.sp,
                lines = 2,
            )
        }
    }
}

@Composable
private fun Answers(ringing: RingingNow, onAction: (RingAction) -> Unit) {
    val isTablet = isTabletSized()
    val stopSize = if (isTablet) 200.dp else 132.dp
    if (ringing.alarms.isNotEmpty()) {
        SnoozeButton(size = if (isTablet) 320.dp else 180.dp) { onAction(RingAction.Snooze) }
    }
    if (!ringing.isQuiet) {
        HoldToStop(size = stopSize) { onAction(RingAction.Stop) }
    }
}

@Composable
private fun SnoozeButton(size: Dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(size)
            .answer(onClick)
            .border(RisoTheme.borders.strong, RisoTheme.colors.outline, CircleShape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space = RisoTheme.spacing.small, Alignment.CenterVertically),
    ) {
        LineIcon(R.drawable.ic_snooze, size = size / 4)
        FittedText(
            text = stringResource(R.string.snooze),
            style = RisoTheme.typography.heading,
            largest = if (isTabletSized()) 40.sp else 26.sp,
            modifier = Modifier.padding(horizontal = RisoTheme.spacing.medium),
        )
    }
}

// Stops only after a hold of about a second, so a sleepy tap can't. The ring fills in four steps, which an e-ink
// screen can show. Keys and screen readers stop with one press.
@Composable
private fun HoldToStop(size: Dp, onStop: () -> Unit) {
    var steps by remember { mutableIntStateOf(0) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
    ) {
        TickRing(
            inked = TICKS * steps / HOLD_STEPS,
            modifier = Modifier
                .size(size)
                .answer(onStop) { steps = it },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LineIcon(R.drawable.ic_stop, size = size / 5)
                Text(stringResource(R.string.stop), style = RisoTheme.typography.label)
            }
        }
        Text(stringResource(R.string.hold_to_stop), style = RisoTheme.typography.supporting)
    }
}

// A ring may join or leave while a finger or key is down. Keep the action from the start of that press.
@Composable
private fun Modifier.answer(onAnswer: () -> Unit, onStep: ((Int) -> Unit)? = null): Modifier {
    val current by rememberUpdatedState(onAnswer)
    return risoFocusRing(outline = CircleShape)
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    val answer = current
                    if (onStep == null) {
                        if (tryAwaitRelease()) answer()
                    } else {
                        coroutineScope {
                            val hold = launch {
                                repeat(HOLD_STEPS) { step ->
                                    delay(STEP_MILLIS)
                                    onStep(step + 1)
                                }
                                answer()
                            }
                            tryAwaitRelease()
                            hold.cancel()
                            onStep(0)
                        }
                    }
                },
            )
        }
        .answerKeys(onAnswer)
        .semantics(mergeDescendants = true) {
            role = Role.Button
            onClick {
                current()
                true
            }
        }
        .focusable()
}

@Composable
private fun Modifier.answerKeys(onAnswer: () -> Unit): Modifier {
    var keyAnswer by remember { mutableStateOf<(() -> Unit)?>(null) }
    return onFocusChanged { if (!it.isFocused) keyAnswer = null }
        .onKeyEvent { event ->
            if (event.key !in pressKeys) return@onKeyEvent false
            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) keyAnswer = onAnswer
            if (event.type == KeyEventType.KeyUp) {
                keyAnswer?.invoke()
                keyAnswer = null
            }
            true
        }
}

private val pressKeys = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)
