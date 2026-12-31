package me.haroldmartin.risoclock.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

private val tablet = 600.dp
private val phoneHeight = 800.dp

/** Whether the window is a tablet's, both ways round. Text and marks grow with it. */
@Composable
@ReadOnlyComposable
internal fun isTabletSized(): Boolean = LocalWindowInfo.current.containerDpSize.let {
    min(it.width, it.height) >= tablet
}

/** Whether everything on a page should be low enough to fit a phone. */
@Composable
@ReadOnlyComposable
internal fun isLowWindow(): Boolean = LocalWindowInfo.current.containerDpSize.height < phoneHeight
