package me.haroldmartin.risoclock.look

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoTheme
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

internal const val TICKS = 60

/** How many of the ring's ticks a share of it inks, rounded up so that a ring is empty only at the end. */
internal fun ticksFor(share: Float): Int = ceil(share * TICKS - ROUNDING).toInt().coerceIn(0..TICKS)

private const val ROUNDING = 1e-4f

private enum class Tick(val inward: Dp, val outward: Dp, val width: Dp) {
    Empty(inward = 3.dp, outward = 3.dp, width = 0.9.dp),
    Ink(inward = 6.dp, outward = 6.dp, width = 2.2.dp),
    Head(inward = 9.dp, outward = 9.dp, width = 3.4.dp),
}

/**
 * Sixty ticks around [content], the first [inked] of them clockwise from twelve in ink. The ring holds still: it
 * changes only when [inked] does. It takes its size from [modifier].
 */
@Composable
internal fun TickRing(inked: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val ink = RisoTheme.colors.content
    val pale = RisoTheme.colors.disabled
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            repeat(TICKS) { index ->
                val tick = when {
                    index >= inked -> Tick.Empty
                    index == inked - 1 && inked < TICKS -> Tick.Head
                    else -> Tick.Ink
                }
                drawTick(index = index, tick = tick, color = if (tick == Tick.Empty) pale else ink)
            }
        }
        content()
    }
}

private fun DrawScope.drawTick(index: Int, tick: Tick, color: Color) {
    val angle = 2 * PI * index / TICKS - PI / 2
    val direction = Offset(x = cos(angle).toFloat(), y = sin(angle).toFloat())
    val radius = size.minDimension / 2 - (Tick.Head.outward + Tick.Head.width / 2).toPx()
    drawLine(
        color = color,
        start = center + direction * (radius - tick.inward.toPx()),
        end = center + direction * (radius + tick.outward.toPx()),
        strokeWidth = tick.width.toPx(),
        cap = StrokeCap.Round,
    )
}
