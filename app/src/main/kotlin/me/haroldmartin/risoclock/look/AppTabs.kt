package me.haroldmartin.risoclock.look

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoTab
import me.haroldmartin.riso.RisoTabBar
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.settings.Tab

internal val Tab.title: Int
    @StringRes get() = when (this) {
        Tab.Alarm -> R.string.alarm
        Tab.Clock -> R.string.clock
        Tab.World -> R.string.world
        Tab.Timer -> R.string.timer
        Tab.Stopwatch -> R.string.stopwatch
    }

private val Tab.icon: Int
    @DrawableRes get() = when (this) {
        Tab.Alarm -> R.drawable.ic_alarm
        Tab.Clock -> R.drawable.ic_clock
        Tab.World -> R.drawable.ic_world
        Tab.Timer -> R.drawable.ic_timer
        Tab.Stopwatch -> R.drawable.ic_stopwatch
    }

private val smallestLabel = 8.dp
private val largestLabel = 15.dp

/** The five tools along the bottom edge. */
@Composable
internal fun AppTabs(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val isTablet = isTabletSized()
    RisoTabBar(modifier) {
        Tab.entries.forEach { tab ->
            RisoTab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { LineIcon(tab.icon, size = if (isTablet) 30.dp else 24.dp) },
            ) { Text(text = stringResource(tab.title), autoSize = labelSizes(isTablet), maxLines = 1) }
        }
    }
}

// The label grows with the user's font size only as far as its tab allows.
@Composable
@ReadOnlyComposable
private fun labelSizes(isTablet: Boolean): TextAutoSize = with(LocalDensity.current) {
    val wanted = if (isTablet) 15.sp else 12.sp
    TextAutoSize.StepBased(
        minFontSize = smallestLabel.toSp(),
        maxFontSize = minOf(wanted.toDp(), largestLabel).toSp(),
        stepSize = 0.25.sp,
    )
}
