package me.haroldmartin.risoclock.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoCheckboxRow
import me.haroldmartin.riso.RisoEmptyState
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoRadioRow
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoSearchField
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
    CitySearch(
        title = stringResource(R.string.add_cities),
        cities = cities.all,
        paging = page.paging,
        onBack = onBack,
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

@Composable
internal fun PageContext.PickCityPage(
    title: String,
    cities: List<City>,
    selected: City?,
    onPick: (City) -> Unit,
    onBack: () -> Unit,
) {
    CitySearch(title = title, cities = cities, paging = paging, onBack = onBack) { city ->
        RisoRadioRow(selected = selected?.id == city.id, onClick = { onPick(city) }) { Text(city.name) }
    }
}

// RisoSearchPicker 0.6.0 always consumes paging keys. Share the app's configurable list for both flows.
@Composable
private fun CitySearch(
    title: String,
    cities: List<City>,
    paging: RisoPaging,
    onBack: () -> Unit,
    row: @Composable (City) -> Unit,
) {
    val search = rememberTextFieldState()
    val sorted = remember(cities) { cities.sortedBy { it.name.plain() } }
    val wanted = search.text.toString().trim().plain()
    val found = remember(sorted, wanted) { sorted.filter { wanted in it.name.plain() } }
    RisoScaffold(
        scrollPanes = false,
        paging = paging,
        topBar = { RisoTopBar(title = title, onBack = onBack) },
        primaryPane = {
            Column(verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.medium)) {
                RisoSearchField(
                    state = search,
                    label = stringResource(R.string.search_cities),
                    onSearch = {},
                    onClear = { search.clearText() },
                )
                if (found.isEmpty()) {
                    RisoEmptyState(message = stringResource(R.string.no_city_found))
                } else {
                    // Riso keeps the top row on list edits. A new query should start at the first result.
                    key(wanted) {
                        PagedList(
                            items = found,
                            itemKey = City::id,
                            paging = paging,
                            modifier = Modifier.weight(1f),
                            itemContent = row,
                        )
                    }
                }
            }
        },
    )
}
