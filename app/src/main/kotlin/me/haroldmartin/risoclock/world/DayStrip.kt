package me.haroldmartin.risoclock.world

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoFocusRing
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.drawNowLine
import me.haroldmartin.risoclock.look.skyColors
import me.haroldmartin.risoclock.look.time
import java.time.Instant

private val barMargin = 7.dp
private val corner = 8.dp
private val hourMark = 5.dp
private val midnightMark = 3.dp

/**
 * One city's part of the day at Here: darkness in ink, and a line at the moment shown. Every strip spans the same
 * hours and has the same width, so the lines stand above each other. A tap asks for the hour under it.
 */
@Composable
internal fun DayStrip(
    row: WorldRow,
    world: World,
    text: TimeText,
    height: Dp,
    onShow: (Instant) -> Unit,
) {
    val (day, shown) = world
    val marks = remember(day, row.local.zone) { day.hoursIn(row.local.zone) }
    val nights = row.city.place?.nights(from = day.start, until = day.end).orEmpty()
    val spoken = spokenDay(row = row, nights = nights, text = text)
    val ink = RisoTheme.colors.content
    val paper = RisoTheme.colors.background
    Column {
        Spacer(
            Modifier
                .risoFocusRing()
                .hourChooser(marks = marks, day = day, shown = shown, spoken = spoken, onShow = onShow)
                .fillMaxWidth()
                .height(height)
                .drawBehind {
                    drawDay(marks = marks, nights = nights, day = day, row = row, colors = ink to paper)
                    drawNowLine(x = day.shareOf(shown) * size.width, ink = ink, paper = paper)
                },
        )
        EdgeTimes(nights = nights, day = day, row = row, text = text)
    }
}

@Composable
private fun spokenDay(row: WorldRow, nights: List<Night>, text: TimeText): String {
    val rise = nights.firstNotNullOfOrNull(Night::sunrise)?.atZone(row.local.zone)
    val set = nights.firstNotNullOfOrNull(Night::sunset)?.atZone(row.local.zone)
    val sun = when {
        rise != null && set != null -> stringResource(R.string.sun_times, text.time(rise), text.time(set))
        nights.isEmpty() -> stringResource(R.string.sun_stays_up)
        else -> stringResource(R.string.sun_stays_down)
    }
    return "${row.city.name}, ${text.time(row.local)}. ".plus(if (row.city.place == null) "" else sun)
}

// Touch chooses the hour under the finger. Keys and screen readers move by an hour.
@Composable
private fun Modifier.hourChooser(
    marks: List<Instant>,
    day: StripDay,
    shown: Instant,
    spoken: String,
    onShow: (Instant) -> Unit,
): Modifier {
    val earlier = stringResource(R.string.hour_earlier)
    val later = stringResource(R.string.hour_later)
    val show by rememberUpdatedState(onShow)
    val move = { direction: Long ->
        val next = if (direction > 0) marks.firstOrNull { it > shown } else marks.lastOrNull { it < shown }
        if (next != null) onShow(next)
    }
    return pointerInput(day, marks) {
        detectTapGestures { point ->
            show(marks.nearestHour(day.timeAt(point.x / size.width)))
        }
    }.onKeyEvent { event ->
        val hours = event.hours()
        if (hours != 0L) move(hours)
        hours != 0L
    }.semantics {
        contentDescription = spoken
        customActions = listOf(
            CustomAccessibilityAction(earlier) {
                move(-1)
                true
            },
            CustomAccessibilityAction(later) {
                move(1)
                true
            },
        )
    }.focusable()
}

private fun KeyEvent.hours(): Long = when {
    type != KeyEventType.KeyDown -> 0
    key == Key.DirectionLeft -> -1
    key == Key.DirectionRight -> 1
    else -> 0
}

private fun DrawScope.drawDay(
    marks: List<Instant>,
    nights: List<Night>,
    day: StripDay,
    row: WorldRow,
    colors: Pair<Color, Color>,
) {
    val (ink, paper) = colors
    val sky = skyColors(ink = ink, paper = paper)
    val dark = nights.map { night -> day.shareOf(night.start)..day.shareOf(night.end) }
    val top = barMargin.toPx()
    val bar = Rect(offset = Offset(x = 0f, y = top), size = Size(width = size.width, height = size.height - 2 * top))
    val outline = Path().apply { addRoundRect(RoundRect(rect = bar, cornerRadius = CornerRadius(corner.toPx()))) }
    clipPath(outline) {
        drawRect(sky.day)
        dark.forEach { night ->
            val width = (night.endInclusive - night.start) * size.width
            drawRect(
                color = sky.night,
                topLeft = Offset(x = night.start * size.width, y = top),
                size = Size(width = width, height = bar.height),
            )
        }
        marks.forEach { hour ->
            val share = day.shareOf(hour)
            drawLine(
                color = if (dark.any { share in it }) sky.day else sky.night,
                start = Offset(x = share * size.width, y = bar.bottom - hourMark.toPx()),
                end = Offset(x = share * size.width, y = bar.bottom),
                strokeWidth = 1.dp.toPx(),
            )
        }
        val midnight = day.shareOf(row.midnightAfter(day.start))
        // A dot at the city's own midnight, where its date changes.
        if (midnight > 0f && midnight < 1f) {
            drawCircle(
                color = if (dark.any { midnight in it }) sky.day else sky.night,
                radius = midnightMark.toPx(),
                center = Offset(x = midnight * size.width, y = size.height / 2),
            )
        }
    }
    drawPath(path = outline, color = ink, style = Stroke(1.dp.toPx()))
}

private fun WorldRow.midnightAfter(time: Instant): Instant {
    val tomorrow = time.atZone(local.zone).toLocalDate().plusDays(1)
    return tomorrow.atStartOfDay(local.zone).toInstant()
}

// Sunrise and sunset under the edges of the night. One that would touch its neighbor is left out.
@Composable
private fun EdgeTimes(nights: List<Night>, day: StripDay, row: WorldRow, text: TimeText) {
    val edges = nights.flatMap { listOfNotNull(it.sunset, it.sunrise) }.sorted()
    Layout(
        content = {
            edges.forEach { edge ->
                Text(text.time(edge.atZone(row.local.zone)), style = RisoTheme.typography.supporting, maxLines = 1)
            }
        },
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(Constraints()) }
        val gap = 6.dp.roundToPx()
        val places = labels.zip(edges) { label, edge ->
            val middle = (day.shareOf(edge) * constraints.maxWidth).toInt()
            (middle - label.width / 2).coerceIn(0, (constraints.maxWidth - label.width).coerceAtLeast(0))
        }
        val ends = places.zip(labels) { left, label -> left + label.width + gap }
        layout(width = constraints.maxWidth, height = labels.maxOfOrNull { it.height } ?: 0) {
            labels.forEachIndexed { index, label ->
                val left = places.getOrElse(index) { 0 }
                val free = ends.getOrElse(index - 1) { 0 }
                if (left >= free || index == 0) label.place(x = left, y = 0)
            }
        }
    }
}
