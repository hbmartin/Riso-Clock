package me.haroldmartin.risoclock.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoClickable
import me.haroldmartin.riso.risoFocusRingPadding

/** A round switch: an inked track and a check when it is on, an outline and a cross when it is off. */
@Composable
internal fun PillSwitch(isOn: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val target = RisoTheme.layout.minimumTouchTarget
    Box(
        modifier = modifier
            .sizeIn(minWidth = target, minHeight = target)
            .risoClickable(role = Role.Switch) { onChange(!isOn) }
            .semantics { toggleableState = ToggleableState(isOn) }
            .risoFocusRingPadding(),
        contentAlignment = Alignment.Center,
    ) { Pill(isOn = isOn, isEnabled = true) }
}

/** A whole row that turns something on or off, with its switch at the end as in L'Heure. */
@Composable
internal fun PillSwitchRow(
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RisoTheme.layout.minimumTouchTarget)
            .risoClickable(enabled = isEnabled, role = Role.Switch) { onChange(!isOn) }
            .semantics(mergeDescendants = true) {
                toggleableState = ToggleableState(isOn)
                if (!isEnabled) disabled()
            }
            .padding(RisoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (isEnabled) LocalContentColor.current else RisoTheme.colors.disabled
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalContentColor provides color, content = content)
        }
        Pill(isOn = isOn, isEnabled = isEnabled)
    }
}

@Composable
private fun Pill(isOn: Boolean, isEnabled: Boolean) {
    val paper = RisoTheme.colors.surface
    val ink = if (isEnabled) RisoTheme.colors.content else RisoTheme.colors.disabled
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 32.dp)
            .background(color = if (isOn) ink else paper, shape = CircleShape)
            .border(width = RisoTheme.borders.standard, color = ink, shape = CircleShape)
            .padding(4.dp),
        contentAlignment = if (isOn) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(color = paper, shape = CircleShape)
                .border(width = RisoTheme.borders.standard, color = ink, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            RisoGlyph(
                glyph = if (isOn) RisoGlyphKind.Check else RisoGlyphKind.Close,
                modifier = Modifier.size(if (isOn) 16.dp else 12.dp),
                color = ink,
            )
        }
    }
}
