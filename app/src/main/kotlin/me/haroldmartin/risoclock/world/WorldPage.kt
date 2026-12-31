package me.haroldmartin.risoclock.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoEmptyState
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.PagedList
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.digitStyle
import me.haroldmartin.risoclock.look.digits
import me.haroldmartin.risoclock.look.half
import me.haroldmartin.risoclock.look.lengthOf
import me.haroldmartin.risoclock.look.shortDay
import java.time.Instant
import java.time.zone.ZoneOffsetTransition
import kotlin.math.abs

private val wideRow = 720.dp

/** What the World page can ask for. */
internal interface WorldActions {
    fun show(time: Instant)

    fun addCities()

    fun chooseHere()

    fun move(id: String, by: Int)

    fun remove(id: String)
}

@Composable
internal fun WorldPage(
    world: World,
    isEditing: Boolean,
    page: PageContext,
    actions: WorldActions,
    topBar: @Composable () -> Unit,
) {
    RisoScaffold(
        scrollPanes = false,
        topBar = topBar,
        primaryPane = {
            PagedList(
                items = world.rows,
                itemKey = { row -> "${row.standing}:${row.city.id}" },
                paging = page.paging,
            ) { row ->
                Column {
                    if (isEditing) {
                        EditRow(row = row, text = page.text, actions = actions)
                    } else {
                        CityRow(row = row, world = world, text = page.text, onShow = actions::show)
                    }
                    if (world.rows.size == 1) {
                        RisoEmptyState(
                            message = stringResource(R.string.no_cities),
                            supporting = stringResource(R.string.no_cities_hint),
                            action = {
                                RisoButton(onClick = actions::addCities) { Text(stringResource(R.string.add_cities)) }
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CityRow(row: WorldRow, world: World, text: TimeText, onShow: (Instant) -> Unit) {
    BoxWithConstraints {
        if (maxWidth >= wideRow) {
            Row(
                modifier = Modifier.padding(bottom = RisoTheme.spacing.large),
                horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large),
            ) {
                CityHeader(row = row, text = text, isLarge = true, modifier = Modifier.width(340.dp))
                Column(Modifier.weight(1f)) {
                    DayStrip(row = row, world = world, text = text, height = 64.dp, onShow = onShow)
                    ClockChange(row = row, text = text)
                }
            }
        } else {
            Column(Modifier.padding(bottom = RisoTheme.spacing.medium)) {
                CityHeader(row = row, text = text, isLarge = false)
                DayStrip(row = row, world = world, text = text, height = 48.dp, onShow = onShow)
                ClockChange(row = row, text = text)
            }
        }
    }
}

@Composable
private fun CityHeader(row: WorldRow, text: TimeText, isLarge: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val style = if (isLarge) RisoTheme.typography.heading else RisoTheme.typography.subheading
            Text(row.city.name, Modifier.semantics { heading() }, style = style)
            Text(describe(row = row, text = text), style = RisoTheme.typography.supporting)
        }
        Text(text.digits(row.local), style = digitStyle(if (isLarge) 52.sp else 34.sp))
        text.half(row.local)?.let { half ->
            Text(half, Modifier.padding(start = 4.dp), style = RisoTheme.typography.supporting)
        }
    }
}

@Composable
private fun describe(row: WorldRow, text: TimeText): String {
    val standing = when (row.standing) {
        Standing.Here -> stringResource(R.string.here)
        Standing.Home -> stringResource(R.string.home)
        Standing.Other -> null
    }
    val difference = if (row.standing == Standing.Here) null else difference(row.ahead)
    val day = when {
        row.dayOffset > 0 -> stringResource(R.string.tomorrow)
        row.dayOffset < 0 -> stringResource(R.string.yesterday)
        row.standing == Standing.Here -> text.shortDay(row.local)
        else -> null
    }
    return listOfNotNull(standing, difference, day).joinToString(" · ")
}

@Composable
@ReadOnlyComposable
private fun difference(minutes: Int): String = if (minutes == 0) {
    stringResource(R.string.same_time)
} else {
    (if (minutes > 0) "+" else "−") + lengthOf(abs(minutes))
}

@Composable
private fun ClockChange(row: WorldRow, text: TimeText) {
    val change: ZoneOffsetTransition = row.change ?: return
    val by = lengthOf(abs(change.duration.toMinutes().toInt()))
    val notice = if (change.isGap) R.string.clocks_forward else R.string.clocks_back
    Text(
        text = stringResource(notice, by, text.shortDay(change.dateTimeBefore)),
        style = RisoTheme.typography.supporting,
    )
}

@Composable
private fun EditRow(row: WorldRow, text: TimeText, actions: WorldActions) {
    Column {
        EditButtons(row = row, text = text, actions = actions)
        HorizontalDivider(color = RisoTheme.colors.outline)
    }
}

@Composable
private fun EditButtons(row: WorldRow, text: TimeText, actions: WorldActions) {
    Row(
        modifier = Modifier.padding(vertical = RisoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.city.name, style = RisoTheme.typography.subheading)
            Text(describe(row = row, text = text), style = RisoTheme.typography.supporting)
        }
        when (row.standing) {
            Standing.Here -> RisoButton(onClick = actions::chooseHere) { Text(stringResource(R.string.change)) }
            Standing.Home -> Unit
            Standing.Other -> MoveButtons(city = row.city, actions = actions)
        }
    }
}

@Composable
private fun MoveButtons(city: City, actions: WorldActions) {
    RisoIconButton(
        onClick = { actions.move(id = city.id, by = -1) },
        contentDescription = stringResource(R.string.move_up, city.name),
    ) { RisoGlyph(RisoGlyphKind.ArrowUp) }
    RisoIconButton(
        onClick = { actions.move(id = city.id, by = 1) },
        contentDescription = stringResource(R.string.move_down, city.name),
    ) { RisoGlyph(RisoGlyphKind.ArrowDown) }
    RisoIconButton(
        onClick = { actions.remove(city.id) },
        contentDescription = stringResource(R.string.remove, city.name),
    ) { RisoGlyph(RisoGlyphKind.Close) }
}
