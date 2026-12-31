@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.look

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.risoClickable
import me.haroldmartin.riso.risoFocusRingPadding

/** The round buttons. A page has one main action, in solid ink, and others in outline. */
internal enum class Disc(val size: Dp, val icon: Dp) {
    Main(size = 76.dp, icon = 34.dp),

    /** The main action where a phone has no room for its name. */
    Low(size = 56.dp, icon = 28.dp),
    Side(size = 56.dp, icon = 26.dp),
}

/** The main action's disc on a page that has to fit a phone. */
@Composable
@ReadOnlyComposable
internal fun mainDisc(): Disc = if (isLowWindow()) Disc.Low else Disc.Main

/** A round button with its name below it, or only spoken when the disc is [Disc.Low]. */
@Composable
internal fun DiscButton(
    @DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit,
    disc: Disc = Disc.Main,
    isEnabled: Boolean = true,
) {
    val isNamed = disc != Disc.Low
    Column(
        modifier = Modifier
            .risoClickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { if (!isNamed) contentDescription = text }
            .risoFocusRingPadding()
            .widthIn(min = if (isNamed) 88.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.extraSmall),
    ) {
        val ink = if (isEnabled) RisoTheme.colors.content else RisoTheme.colors.disabled
        DiscFace(icon = icon, disc = disc, ink = ink, isSolid = disc != Disc.Side && isEnabled)
        if (isNamed) {
            Text(text = text, color = ink, style = RisoTheme.typography.supporting, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DiscFace(@DrawableRes icon: Int, disc: Disc, ink: Color, isSolid: Boolean) {
    val paper = RisoTheme.colors.surface
    Box(
        modifier = Modifier
            .size(disc.size)
            .background(color = if (isSolid) ink else paper, shape = CircleShape)
            .border(width = RisoTheme.borders.standard, color = ink, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (isSolid) paper else ink) {
            LineIcon(icon, size = disc.icon)
        }
    }
}
