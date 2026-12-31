package me.haroldmartin.risoclock.look

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.haroldmartin.riso.RisoTheme

/** One of the app's line icons in the surrounding content color. The control that holds it describes it. */
@Composable
internal fun LineIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Icon(painter = painterResource(icon), contentDescription = null, modifier = modifier.size(size))
}

/** An icon and a label for the inside of a button. */
@Composable
@Suppress("UnusedReceiverParameter")
internal fun RowScope.IconLabel(@DrawableRes icon: Int, text: String) {
    LineIcon(icon)
    Spacer(Modifier.width(RisoTheme.spacing.small))
    Text(text)
}
