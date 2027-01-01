package me.haroldmartin.risoclock.look

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoFocusRing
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

/** The five tools along the bottom edge. Riso has no tab bar, so this follows its rules for selection and focus. */
@Composable
internal fun AppTabs(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(thickness = RisoTheme.borders.standard, color = RisoTheme.colors.outline)
        Row(
            modifier = Modifier
                .widthIn(max = RisoTheme.layout.singlePaneMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Tab.entries.forEach { tab ->
                AppTab(
                    tab = tab,
                    isSelected = tab == selected,
                    onSelect = { onSelect(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AppTab(tab: Tab, isSelected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .risoFocusRing()
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onSelect,
            )
            .heightIn(min = 58.dp)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(space = 2.dp, alignment = Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val isTablet = isTabletSized()
        PillIcon(icon = tab.icon, isSelected = isSelected, isTablet = isTablet)
        Text(
            text = stringResource(tab.title),
            style = RisoTheme.typography.supporting,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            autoSize = labelSizes(isTablet),
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

// A solid pill of ink stands behind the icon of the tab that is open.
@Composable
private fun PillIcon(@DrawableRes icon: Int, isSelected: Boolean, isTablet: Boolean) {
    val pill = Modifier.background(color = RisoTheme.colors.content, shape = CircleShape)
    val color = if (isSelected) RisoTheme.colors.surface else RisoTheme.colors.content
    Box(
        modifier = Modifier
            .size(width = if (isTablet) 72.dp else 52.dp, height = if (isTablet) 38.dp else 30.dp)
            .then(if (isSelected) pill else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides color) {
            LineIcon(icon, size = if (isTablet) 30.dp else 24.dp)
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
