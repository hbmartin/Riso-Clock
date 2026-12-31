package me.haroldmartin.risoclock.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.settings.BandChoice
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private val bandHeight = 22.dp
private val hairline = 1.dp
private val line = 1.2.dp

/** The part of today that is dark, and how much of today is over, both as shares of the day. */
internal data class DayShares(val nights: List<ClosedFloatingPointRange<Float>>, val now: Float)

/** The pattern along the top edge of a page. It never moves, except that Today's daylight follows the sun. */
@Composable
internal fun Band(choice: BandChoice, day: DayShares, modifier: Modifier = Modifier) {
    if (choice == BandChoice.None) return
    val ink = RisoTheme.colors.content
    val paper = RisoTheme.colors.background
    Spacer(
        modifier
            .fillMaxWidth()
            .height(bandHeight)
            .drawWithCache {
                onDrawBehind {
                    clipRect {
                        when (choice) {
                            BandChoice.Dials -> drawDials(ink)
                            BandChoice.Ruler -> drawRuler(ink)
                            BandChoice.SunMoon -> drawSunMoon(ink)
                            BandChoice.Daylight -> drawDaylight(day = day, ink = ink, paper = paper)
                            BandChoice.None -> Unit
                        }
                    }
                    val bottom = size.height - hairline.toPx() / 2
                    drawLine(
                        color = ink,
                        start = Offset(x = 0f, y = bottom),
                        end = Offset(x = size.width, y = bottom),
                        strokeWidth = hairline.toPx(),
                    )
                }
            },
    )
}

private fun DrawScope.columns(width: Dp): Int = ceil(size.width / width.toPx()).toInt() + 1

// Rows of half dials, like clocks rising over a horizon.
private val dialRadius = 19.dp
private const val DIAL_MARKS = 6
private const val MARK_INNER = 0.70f
private const val MARK_OUTER = 0.86f
private const val HUB_SHARE = 0.16f

private fun DrawScope.drawDials(ink: Color) {
    val radius = dialRadius.toPx()
    val stroke = Stroke(line.toPx())
    repeat(columns(dialRadius * 2)) { column ->
        val middle = Offset(x = (2 * column + 1) * radius, y = size.height)
        drawCircle(color = ink, radius = radius - stroke.width, center = middle, style = stroke)
        drawCircle(color = ink, radius = radius * HUB_SHARE, center = middle)
        repeat(DIAL_MARKS + 1) { mark ->
            val angle = PI * mark / DIAL_MARKS
            val direction = Offset(x = -cos(angle).toFloat(), y = -sin(angle).toFloat())
            drawLine(
                color = ink,
                start = middle + direction * (radius * MARK_INNER),
                end = middle + direction * (radius * MARK_OUTER),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

private val rulerStep = 6.dp
private const val FIVE = 5
private const val FIFTEEN = 15
private val shortMark = 5.dp
private val middleMark = 9.dp
private val longMark = 15.dp

private fun DrawScope.drawRuler(ink: Color) {
    repeat(columns(rulerStep)) { minute ->
        val length = when {
            minute % FIFTEEN == 0 -> longMark
            minute % FIVE == 0 -> middleMark
            else -> shortMark
        }
        val left = minute * rulerStep.toPx()
        drawLine(
            color = ink,
            start = Offset(x = left, y = size.height - length.toPx()),
            end = Offset(x = left, y = size.height),
            strokeWidth = line.toPx(),
        )
    }
}

private val skyStep = 34.dp
private val discRadius = 4.5.dp
private const val RAYS = 8
private const val RAY_START = 1.45f
private const val RAY_END = 1.95f
private const val SHADOW = 0.55f

private fun DrawScope.drawSunMoon(ink: Color) {
    repeat(columns(skyStep)) { column ->
        val middle = Offset(x = (column + 1f / 2) * skyStep.toPx(), y = size.height / 2)
        if (column % 2 == 0) drawSun(middle = middle, ink = ink) else drawMoon(middle = middle, ink = ink)
    }
}

private fun DrawScope.drawSun(middle: Offset, ink: Color) {
    val radius = discRadius.toPx()
    drawCircle(color = ink, radius = radius, center = middle, style = Stroke(line.toPx()))
    repeat(RAYS) { ray ->
        val angle = 2 * PI * ray / RAYS
        val direction = Offset(x = cos(angle).toFloat(), y = sin(angle).toFloat())
        drawLine(
            color = ink,
            start = middle + direction * (radius * RAY_START),
            end = middle + direction * (radius * RAY_END),
            strokeWidth = line.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawMoon(middle: Offset, ink: Color) {
    val radius = discRadius.toPx() * RAY_START
    val disc = Path().apply { addOval(Rect(center = middle, radius = radius)) }
    val shadow = Path().apply { addOval(Rect(center = middle + Offset(x = radius * SHADOW, y = 0f), radius = radius)) }
    drawPath(path = Path.combine(PathOperation.Difference, disc, shadow), color = ink)
}

private const val HOURS = 24
private const val SIX = 6
private val nowWidth = 3.dp
private val nowMargin = 2.dp

/** Darkness is black and daylight white in either theme. */
internal data class SkyColors(val day: Color, val night: Color)

internal fun skyColors(ink: Color, paper: Color): SkyColors {
    val isPaperLight = paper.luminance() > ink.luminance()
    return SkyColors(day = if (isPaperLight) paper else ink, night = if (isPaperLight) ink else paper)
}

private fun DrawScope.drawDaylight(day: DayShares, ink: Color, paper: Color) {
    val sky = skyColors(ink = ink, paper = paper)
    drawRect(sky.day)
    repeat(HOURS) { hour ->
        val left = size.width * hour / HOURS
        val length = if (hour % SIX == 0) middleMark else shortMark
        drawLine(
            color = sky.night,
            start = Offset(x = left, y = size.height - length.toPx()),
            end = Offset(x = left, y = size.height),
            strokeWidth = line.toPx(),
        )
    }
    day.nights.forEach { night ->
        drawRect(
            color = sky.night,
            topLeft = Offset(x = night.start * size.width, y = 0f),
            size = Size(width = (night.endInclusive - night.start) * size.width, height = size.height),
        )
    }
    drawNowLine(x = day.now * size.width, ink = ink, paper = paper)
}

/** An upright line that shows on paper and on ink. */
internal fun DrawScope.drawNowLine(x: Float, ink: Color, paper: Color) {
    val width = nowWidth.toPx()
    val halo = width + 2 * nowMargin.toPx()
    drawRect(color = paper, topLeft = Offset(x = x - halo / 2, y = 0f), size = Size(width = halo, height = size.height))
    drawRect(color = ink, topLeft = Offset(x = x - width / 2, y = 0f), size = Size(width = width, height = size.height))
}
