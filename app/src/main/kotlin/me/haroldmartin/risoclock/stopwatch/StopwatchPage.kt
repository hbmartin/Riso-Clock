package me.haroldmartin.risoclock.stopwatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoButtonEmphasis
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.FittedText
import me.haroldmartin.risoclock.look.IconLabel
import me.haroldmartin.risoclock.look.Page
import me.haroldmartin.risoclock.look.TickRing
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.isTabletSized
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Stopwatch
import me.haroldmartin.risoclock.schedule.isRunning
import me.haroldmartin.risoclock.schedule.lapLengths
import me.haroldmartin.risoclock.schedule.total

/** The Stopwatch tab. It shows whole seconds while it runs, which an e-ink screen can follow. */
@Composable
internal fun StopwatchPage(
    stopwatch: Stopwatch?,
    now: Moment,
    paging: RisoPaging,
    actions: StopwatchActions,
    topBar: @Composable () -> Unit,
) {
    val display = stopwatch ?: Stopwatch()
    val total = display.total(now)
    Page(topBar = topBar, paging = paging) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large),
        ) {
            val isTablet = isTabletSized()
            TickRing(inked = display.ticks(now), modifier = Modifier.size(if (isTablet) 460.dp else 270.dp)) {
                FittedText(
                    text = stopwatchText(millis = total, isExact = !display.isRunning && total > 0),
                    style = digitStyle(64.sp).copy(textAlign = TextAlign.Center),
                    largest = if (isTablet) 112.sp else 64.sp,
                    modifier = Modifier.padding(horizontal = 34.dp),
                )
            }
            Buttons(stopwatch = display, hasStarted = total > 0, actions = actions, isReady = stopwatch != null)
            Laps(display)
        }
    }
}

@Composable
private fun Buttons(stopwatch: Stopwatch, hasStarted: Boolean, actions: StopwatchActions, isReady: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
        val size = Modifier.heightIn(min = 60.dp).widthIn(min = 130.dp)
        if (stopwatch.isRunning) {
            RisoButton(onClick = actions::lap, modifier = size) {
                IconLabel(icon = R.drawable.ic_lap, text = stringResource(R.string.lap))
            }
            RisoButton(onClick = actions::stop, modifier = size, emphasis = RisoButtonEmphasis.Strong) {
                IconLabel(icon = R.drawable.ic_pause, text = stringResource(R.string.stop))
            }
        } else {
            if (hasStarted) {
                RisoButton(onClick = actions::reset, modifier = size) {
                    IconLabel(icon = R.drawable.ic_reset, text = stringResource(R.string.reset))
                }
            }
            RisoButton(
                onClick = actions::start,
                enabled = isReady,
                modifier = size,
                emphasis = RisoButtonEmphasis.Strong,
            ) {
                IconLabel(icon = R.drawable.ic_play, text = stringResource(R.string.start))
            }
        }
    }
}

// The newest lap comes first, so that a new one appears where the user looks.
@Composable
private fun Laps(stopwatch: Stopwatch) {
    val laps = stopwatch.lapLengths.zip(stopwatch.laps).withIndex().reversed()
    Column(Modifier.widthIn(max = 520.dp)) {
        laps.forEach { (index, lap) ->
            val (length, end) = lap
            Row(Modifier.fillMaxWidth().padding(vertical = RisoTheme.spacing.small)) {
                val style = digitStyle(size = 20.sp, weight = FontWeight.Normal)
                Text(stringResource(R.string.lap_number, index + 1), Modifier.weight(1f), style = style)
                Text(stopwatchText(millis = length, isExact = true), style = style)
                Text(
                    text = stopwatchText(millis = end, isExact = true),
                    modifier = Modifier.weight(1f),
                    style = style,
                    textAlign = TextAlign.End,
                )
            }
            HorizontalDivider(color = RisoTheme.colors.disabled)
        }
    }
}
