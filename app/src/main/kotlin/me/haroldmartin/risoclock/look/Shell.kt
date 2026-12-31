package me.haroldmartin.risoclock.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import me.haroldmartin.riso.RisoTheme

/** What surrounds every page: the band above it and, on the main pages, the tabs below. */
@Composable
internal fun Shell(
    band: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(RisoTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        band()
        Box(Modifier.weight(1f)) { content() }
        tabs()
    }
}
