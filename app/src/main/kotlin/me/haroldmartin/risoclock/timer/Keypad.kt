package me.haroldmartin.risoclock.timer

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoButtonEmphasis
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.FittedText
import me.haroldmartin.risoclock.look.IconLabel
import me.haroldmartin.risoclock.look.LineIcon
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.isLowWindow

private const val DIGITS = 6
private const val PAIR = 2
private const val SECOND = 1000L
private const val MINUTE = 60 * SECOND
private const val HOUR = 60 * MINUTE
private const val DOUBLE_ZERO = "00"
private val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))

/** The digits typed so far, filling hours, minutes and seconds from the right as on a microwave. */
internal fun String.typed(digits: String): String =
    (this + digits).trimStart('0').let { if (it.length > DIGITS) this else it }

private fun String.pairs(): List<String> = padStart(DIGITS, '0').chunked(PAIR)

/** The length in milliseconds. "90" is ninety seconds. */
internal fun String.toLength(): Long =
    pairs().zip(listOf(HOUR, MINUTE, SECOND)).sumOf { (pair, unit) -> (pair.toLongOrNull() ?: 0) * unit }

/** Types a timer's length. A keyboard's digits, Backspace and Enter work as well. */
@Composable
internal fun Keypad(
    entry: String,
    quickLengths: List<Long>,
    onEntry: (String) -> Unit,
    onStart: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    SideEffect(focus) { focus.requestFocus() }
    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .onKeyEvent { event ->
                event.type == KeyEventType.KeyDown && event.type(entry = entry, onEntry = onEntry, onStart = onStart)
            }
            .focusRequester(focus)
            .focusable(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
    ) {
        val height = if (isLowWindow()) 48.dp else 76.dp
        val gap = Modifier.padding(bottom = RisoTheme.spacing.extraSmall)
        Entry(entry = entry, modifier = gap)
        if (onStart != null) QuickLengths(lengths = quickLengths, onStart = onStart, modifier = gap)
        keys.forEach { row ->
            KeyRow { row.forEach { digit -> DigitKey(digit = digit, height = height) { onEntry(entry.typed(digit)) } } }
        }
        KeyRow {
            DigitKey(digit = DOUBLE_ZERO, height = height) { onEntry(entry.typed(DOUBLE_ZERO)) }
            DigitKey(digit = "0", height = height) { onEntry(entry.typed("0")) }
            val eraseLabel = stringResource(R.string.erase)
            RisoButton(
                onClick = { onEntry(entry.dropLast(1)) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = height)
                    .semantics { contentDescription = eraseLabel },
            ) { LineIcon(R.drawable.ic_backspace, size = 28.dp) }
        }
        val length = entry.toLength()
        RisoButton(
            onClick = { onStart?.invoke(length) },
            modifier = Modifier.padding(top = RisoTheme.spacing.extraSmall).heightIn(min = 52.dp).widthIn(min = 200.dp),
            enabled = length > 0 && onStart != null,
            emphasis = RisoButtonEmphasis.Strong,
        ) { IconLabel(icon = R.drawable.ic_play, text = stringResource(R.string.start)) }
    }
}

private fun KeyEvent.type(entry: String, onEntry: (String) -> Unit, onStart: ((Long) -> Unit)?): Boolean {
    val digit = utf16CodePoint.toChar().takeIf { it in '0'..'9' }
    when {
        digit != null -> onEntry(entry.typed(digit.toString()))
        key == Key.Backspace -> onEntry(entry.dropLast(1))
        key in startKeys && entry.toLength() > 0 && onStart != null -> onStart(entry.toLength())
        else -> return false
    }
    return true
}

private val startKeys = setOf(Key.Enter, Key.NumPadEnter)

@Composable
private fun Entry(entry: String, modifier: Modifier = Modifier) {
    val units = listOf(R.string.hours_short, R.string.minutes_short, R.string.seconds_short)
    val text = entry.pairs().zip(units).map { (pair, unit) -> pair + stringResource(unit) }.joinToString(" ")
    val color = if (entry.isEmpty()) RisoTheme.colors.disabled else RisoTheme.colors.content
    FittedText(
        text = text,
        style = digitStyle(48.sp).copy(color = color, textAlign = TextAlign.Center),
        largest = if (isLowWindow()) 48.sp else 72.sp,
        modifier = modifier,
    )
}

@Composable
private fun QuickLengths(lengths: List<Long>, onStart: (Long) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(space = RisoTheme.spacing.small, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        maxLines = if (isLowWindow()) 1 else 2,
    ) {
        lengths.forEach { length ->
            val isWhole = length % MINUTE == 0L && length < HOUR
            val text = if (isWhole) {
                stringResource(R.string.length_minutes, (length / MINUTE).toInt())
            } else {
                clockText(length)
            }
            RisoButton(onClick = { onStart(length) }) { Text(text) }
        }
    }
}

// Keypads count from the left in every language.
@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
            content = content,
        )
    }
}

@Composable
private fun RowScope.DigitKey(digit: String, height: Dp, onClick: () -> Unit) {
    RisoButton(onClick = onClick, modifier = Modifier.weight(1f).heightIn(min = height)) {
        Text(digit, style = digitStyle(size = 26.sp, weight = FontWeight.Normal))
    }
}
