package me.haroldmartin.risoclock.look

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val SMALLEST = 8
private const val STEP = 2

/** Text as large as its place allows, up to [largest]. It never leaves its place and never breaks a word. */
@Composable
internal fun FittedText(
    text: String,
    style: TextStyle,
    largest: TextUnit,
    modifier: Modifier = Modifier,
    lines: Int = 1,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(lineHeight = TextUnit.Unspecified),
        autoSize = remember(largest) { WholeWords(largest) },
        maxLines = lines,
        softWrap = lines > 1,
    )
}

private class WholeWords(private val largest: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val sizes = (SMALLEST..largest.value.toInt() step STEP).toList()
        val tooLarge = sizes.binarySearch { size ->
            val layout = performLayout(constraints = constraints, text = text, fontSize = size.sp)
            if (layout.isWhole()) -1 else 1
        }
        // The search ends between the last size that fits and the first that doesn't.
        return (sizes.getOrNull(-tooLarge - 2) ?: SMALLEST).sp
    }

    override fun equals(other: Any?): Boolean = other is WholeWords && other.largest == largest

    override fun hashCode(): Int = largest.hashCode()
}

private fun TextLayoutResult.isWhole(): Boolean {
    val text = layoutInput.text.text
    val breaks = (0 until lineCount - 1).map { getLineEnd(it) }
    return !hasVisualOverflow && breaks.none { end -> text.isWordPartAt(end - 1) && text.isWordPartAt(end) }
}

// Chinese has no spaces, so a line may end after any of its characters.
private fun String.isWordPartAt(index: Int): Boolean =
    getOrNull(index)?.let { it.isLetter() && !Character.isIdeographic(it.code) } == true
