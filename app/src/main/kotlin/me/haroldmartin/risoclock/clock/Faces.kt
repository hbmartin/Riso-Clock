package me.haroldmartin.risoclock.clock

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.Dial
import me.haroldmartin.risoclock.look.FittedText
import me.haroldmartin.risoclock.look.Serif
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.day
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.digits
import me.haroldmartin.risoclock.look.half
import me.haroldmartin.risoclock.look.overline
import me.haroldmartin.risoclock.look.weekday
import me.haroldmartin.risoclock.settings.FaceChoice
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import java.util.Locale

/** One of the four clocks. It fills the width it gets and follows [now]. */
@Composable
internal fun Face(choice: FaceChoice, now: ZonedDateTime, text: TimeText, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val isLarge = min(maxWidth, maxHeight) >= largeFace
        when (choice) {
            FaceChoice.Digits -> DigitsFace(now = now, text = text, isLarge = isLarge)
            FaceChoice.Dial -> DialFace(now = now, text = text, isLarge = isLarge)
            FaceChoice.Plate -> PlateFace(now = now, text = text, isLarge = isLarge)
            FaceChoice.Words -> WordsFace(now = now, text = text, isLarge = isLarge)
        }
    }
}

private val largeFace = 560.dp

// The faces are drawn at this size and then made smaller as a whole, so that the picture is true.
private val drawnSize = 420.dp

/** A small picture of a face. */
@Composable
internal fun Miniature(choice: FaceChoice, now: ZonedDateTime, text: TimeText, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        val shrink = maxWidth / drawnSize
        Face(
            choice = choice,
            now = now,
            text = text,
            modifier = Modifier.requiredSize(drawnSize).graphicsLayer {
                scaleX = shrink
                scaleY = shrink
            },
        )
    }
}

@Composable
private fun DateLine(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    Text(
        text = text.day(now).uppercase(text.locale),
        style = RisoTheme.typography.overline.copy(fontSize = if (isLarge) 22.sp else 15.sp),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun DigitsFace(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FittedText(
            text = text.digits(now),
            style = digitStyle(120.sp).copy(textAlign = TextAlign.Center),
            largest = 480.sp,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        text.half(now)?.let { Text(it, style = RisoTheme.typography.subheading) }
        DateLine(now = now, text = text, isLarge = isLarge)
    }
}

@Composable
private fun DialFace(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large),
    ) {
        Dial(now.toLocalTime(), Modifier.weight(weight = 1f, fill = false).widthIn(max = 720.dp))
        DateLine(now = now, text = text, isLarge = isLarge)
    }
}

@Composable
private fun PlateFace(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    val outline = RisoTheme.colors.outline
    val shape = RisoTheme.shapes.surface
    Column(
        modifier = Modifier
            .widthIn(max = if (isLarge) 640.dp else 400.dp)
            .border(RisoTheme.borders.strong, outline, shape)
            .padding(6.dp)
            .border(1.dp, outline, RisoTheme.shapes.control)
            .padding(RisoTheme.spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
    ) {
        Text(
            text = text.weekday(now).uppercase(text.locale),
            style = RisoTheme.typography.overline.copy(fontSize = if (isLarge) 22.sp else 15.sp),
        )
        FittedText(
            text = now.dayOfMonth.toString(),
            style = digitStyle(size = 120.sp).copy(textAlign = TextAlign.Center),
            largest = if (isLarge) 280.sp else 150.sp,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        FittedText(
            text = listOfNotNull(text.digits(now), text.half(now)).joinToString(" "),
            style = digitStyle(size = 40.sp, weight = FontWeight.Normal).copy(textAlign = TextAlign.Center),
            largest = if (isLarge) 80.sp else 44.sp,
        )
        YearFacts(now = now, text = text, isLarge = isLarge)
    }
}

@Composable
private fun YearFacts(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    val left = now.toLocalDate().lengthOfYear() - now.dayOfYear
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = RisoTheme.spacing.medium),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = RisoTheme.typography.supporting
            .copy(fontFamily = Serif, fontSize = if (isLarge) 20.sp else 15.sp, lineHeight = TextUnit.Unspecified)
        val week = now.get(WeekFields.of(text.locale).weekOfWeekBasedYear())
        Text(stringResource(R.string.week_number, week), Modifier.weight(1f), style = style)
        Text(
            text = stringResource(R.string.day_number, now.dayOfYear),
            modifier = Modifier.weight(1f),
            style = style,
            textAlign = TextAlign.Center,
        )
        Text(
            text = pluralStringResource(R.plurals.days_left, left, left),
            modifier = Modifier.weight(1f),
            style = style,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun WordsFace(now: ZonedDateTime, text: TimeText, isLarge: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large),
    ) {
        // Chinese has no italics, and slanting its characters only makes them harder to read.
        val isSlanted = text.locale.language != Locale.CHINESE.language
        FittedText(
            text = now.toLocalTime().inWords(text.locale),
            style = RisoTheme.typography.heading.copy(
                fontStyle = if (isSlanted) FontStyle.Italic else FontStyle.Normal,
                textAlign = TextAlign.Center,
                lineBreak = LineBreak.Heading,
            ),
            largest = if (isLarge) 132.sp else 64.sp,
            modifier = Modifier.weight(weight = 1f, fill = false).widthIn(max = 820.dp),
            lines = 4,
        )
        DateLine(now = now, text = text, isLarge = isLarge)
    }
}
