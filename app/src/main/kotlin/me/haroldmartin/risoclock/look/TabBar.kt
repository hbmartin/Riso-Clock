package me.haroldmartin.risoclock.look

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.Route
import me.haroldmartin.risoclock.settings.Tab

/** The title of a main page, its own buttons and the way to Settings. */
@Composable
internal fun TabBar(tab: Tab, navigator: Navigator, actions: @Composable RowScope.() -> Unit = {}) {
    RisoTopBar(
        title = stringResource(tab.title),
        actions = {
            actions()
            RisoIconButton(
                onClick = { navigator.open(Route.Settings) },
                contentDescription = stringResource(R.string.settings),
            ) { RisoGlyph(RisoGlyphKind.Settings) }
        },
    )
}

/** Adds something from the top bar, where a short window has no room for a disc. */
@Composable
internal fun AddIcon(text: String, onClick: () -> Unit) {
    RisoIconButton(onClick = onClick, contentDescription = text) { RisoGlyph(RisoGlyphKind.Plus) }
}
