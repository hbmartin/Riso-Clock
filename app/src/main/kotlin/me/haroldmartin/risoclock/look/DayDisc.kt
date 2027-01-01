package me.haroldmartin.risoclock.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoClickable
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** A weekday as one letter in a disc, solid while the day is chosen. Give seven of them the same weight in a row. */
@Composable
internal fun DayDisc(
    day: DayOfWeek,
    locale: Locale,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    val ink = RisoTheme.colors.content
    val paper = RisoTheme.colors.surface
    Box(
        modifier = modifier
            .heightIn(min = RisoTheme.layout.minimumTouchTarget)
            .risoClickable(role = Role.Checkbox) { onChange(!isOn) }
            .semantics {
                contentDescription = name
                toggleableState = ToggleableState(isOn)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 52.dp)
                .padding(3.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(color = if (isOn) ink else paper, shape = CircleShape)
                .border(width = RisoTheme.borders.standard, color = ink, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            FittedText(
                text = day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                style = RisoTheme.typography.label.copy(
                    color = if (isOn) paper else ink,
                    fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                ),
                largest = 18.sp,
            )
        }
    }
}
