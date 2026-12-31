package me.haroldmartin.risoclock.look

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import me.haroldmartin.riso.RisoTheme
import java.time.LocalTime

private const val HOURS = 12
private const val DEGREES = 360f
private const val MINUTES = 60f

// The dial's measures are L'Heure's (gen/analog.py, Apache-2.0): a circle of radius 500 with room for its stroke.
private const val HALF_FRAME = 505f
private const val RING = 500f
private const val MARK_END = 478f
private const val MARK_START = 440f
private const val QUARTER_START = 415f
private const val RING_WIDTH = 5f
private const val MARK_WIDTH = 7f
private const val HUB = 17f

private data class Hand(val width: Float, val length: Float, val tail: Float)

private val hourHand = Hand(width = 15f, length = 270f, tail = 50f)
private val minuteHand = Hand(width = 9f, length = 420f, tail = 60f)

/** A clock with hands. It has no second hand, so it changes once a minute. The caller describes it. */
@Composable
internal fun Dial(time: LocalTime, modifier: Modifier = Modifier) {
    val ink = RisoTheme.colors.content
    Canvas(modifier.aspectRatio(1f)) {
        val unit = size.minDimension / (2 * HALF_FRAME)
        drawCircle(color = ink, radius = RING * unit, style = Stroke(RING_WIDTH * unit))
        repeat(HOURS) { hour -> drawMark(hour = hour, unit = unit, color = ink) }
        val minute = time.minute / MINUTES
        drawHand(hand = hourHand, turn = (time.hour % HOURS + minute) / HOURS, unit = unit, color = ink)
        drawHand(hand = minuteHand, turn = minute, unit = unit, color = ink)
        drawCircle(color = ink, radius = HUB * unit)
    }
}

private fun DrawScope.drawMark(hour: Int, unit: Float, color: Color) {
    val start = if (hour % 3 == 0) QUARTER_START else MARK_START
    rotate(DEGREES * hour / HOURS) {
        drawLine(
            color = color,
            start = center - Offset(x = 0f, y = start * unit),
            end = center - Offset(x = 0f, y = MARK_END * unit),
            strokeWidth = MARK_WIDTH * unit,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawHand(hand: Hand, turn: Float, unit: Float, color: Color) {
    rotate(DEGREES * turn) {
        drawRoundRect(
            color = color,
            topLeft = center - Offset(x = hand.width / 2 * unit, y = hand.length * unit),
            size = Size(width = hand.width * unit, height = (hand.length + hand.tail) * unit),
            cornerRadius = CornerRadius(hand.width / 2 * unit),
        )
    }
}
