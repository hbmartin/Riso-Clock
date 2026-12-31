package me.haroldmartin.risoclock.world

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.AppState
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.Route
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.page
import me.haroldmartin.risoclock.settings.Tab
import java.time.Instant

@Composable
internal fun WorldTab(state: AppState, actions: AppActions, navigator: Navigator) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(enabled = shown != null) { shown = null }
    BackHandler(enabled = isEditing) { isEditing = false }
    val world = state.settings.settings
        .world(cities = state.cities, now = state.now, shown = shown?.let(Instant::ofEpochMilli))
    WorldPage(
        world = world,
        isEditing = isEditing,
        page = state.page,
        actions = object : WorldActions {
            override fun show(time: Instant) {
                shown = time.toEpochMilli()
            }

            override fun addCities() = navigator.open(Route.AddCities)

            override fun chooseHere() = navigator.open(Route.Here)

            override fun move(id: String, by: Int) = actions.edit { copy(cities = cities.moved(id = id, by = by)) }

            override fun remove(id: String) = actions.edit { copy(cities = cities - id) }
        },
        topBar = {
            TabBar(tab = Tab.World, navigator = navigator) {
                if (isEditing) {
                    RisoButton(onClick = { isEditing = false }) { Text(stringResource(R.string.done)) }
                } else {
                    if (shown != null) RisoButton(onClick = { shown = null }) { Text(stringResource(R.string.now)) }
                    RisoIconButton(
                        onClick = { isEditing = true },
                        contentDescription = stringResource(R.string.edit),
                    ) { RisoGlyph(RisoGlyphKind.Edit) }
                    RisoIconButton(
                        onClick = { navigator.open(Route.AddCities) },
                        contentDescription = stringResource(R.string.add_cities),
                    ) { RisoGlyph(RisoGlyphKind.Plus) }
                }
            }
        },
    )
}

/** The list with one item moved up or down. At the edge it stays where it is. */
internal fun List<String>.moved(id: String, by: Int): List<String> {
    if (id !in this) return this
    val others = this - id
    val target = (indexOf(id) + by).coerceIn(0, others.size)
    return others.take(target) + id + others.drop(target)
}
