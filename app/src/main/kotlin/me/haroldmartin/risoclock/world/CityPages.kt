package me.haroldmartin.risoclock.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoCheckboxRow
import me.haroldmartin.riso.RisoEmptyState
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoSearchField
import me.haroldmartin.riso.RisoSearchPicker
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.PagedList
import me.haroldmartin.risoclock.look.time
import java.text.Normalizer

private val marks = Regex("\\p{Mn}+")

// Finds "São Paulo" for "sao" and "Zürich" for "zur".
private fun String.plain(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(regex = marks, replacement = "").lowercase()

/** Searches the list and ticks any number of cities. */
@Composable
internal fun AddCitiesPage(
    cities: Cities,
    chosen: List<String>,
    page: PageContext,
    onToggle: (id: String, isChosen: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val search = rememberTextFieldState()
    val sorted = remember(cities) { cities.all.sortedBy { it.name.plain() } }
    val wanted = search.text.toString().trim().plain()
    val found = remember(sorted, wanted) { sorted.filter { wanted in it.name.plain() } }
    RisoScaffold(
        scrollPanes = false,
        topBar = { RisoTopBar(title = stringResource(R.string.add_cities), onBack = onBack) },
        primaryPane = {
            Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
                RisoSearchField(
                    state = search,
                    label = stringResource(R.string.search_cities),
                    onSearch = {},
                    onClear = {},
                )
                if (found.isEmpty()) RisoEmptyState(message = stringResource(R.string.no_city_found))
                PagedList(
                    items = found,
                    itemKey = City::id,
                    paging = page.paging,
                    modifier = Modifier.weight(1f),
                ) { city ->
                    RisoCheckboxRow(
                        checked = city.id in chosen,
                        onCheckedChange = { isChosen -> onToggle(city.id, isChosen) },
                    ) {
                        Text(city.name, Modifier.weight(1f))
                        Text(
                            text = page.text.time(page.now.withZoneSameInstant(city.zone)),
                            style = RisoTheme.typography.supporting,
                        )
                    }
                }
            }
        },
    )
}

/** Searches the list for one city. */
@Composable
internal fun PickCityPage(
    title: String,
    cities: List<City>,
    selected: City?,
    onPick: (City) -> Unit,
    onBack: () -> Unit,
) {
    val sorted = remember(cities) { cities.sortedBy { it.name.plain() } }
    RisoScaffold(
        scrollPanes = false,
        topBar = { RisoTopBar(title = title, onBack = onBack) },
        primaryPane = {
            RisoSearchPicker(
                options = sorted,
                selected = selected,
                onSelectionChange = onPick,
                label = stringResource(R.string.search_cities),
                optionLabel = { city -> city.name },
            )
        },
    )
}
