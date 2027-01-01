package me.haroldmartin.risoclock.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import me.haroldmartin.riso.RisoPageKeys
import me.haroldmartin.riso.RisoPagedColumn
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.rememberRisoPagedListState
import me.haroldmartin.riso.rememberRisoScaffoldPagingState

/** A page whose content turns by whole pages, with the device's page buttons too. */
@Composable
internal fun Page(
    topBar: @Composable () -> Unit,
    paging: RisoPaging,
    bottomBar: (@Composable () -> Unit)? = null,
    spacing: Dp = RisoTheme.spacing.medium,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pages = rememberRisoScaffoldPagingState()
    RisoPageKeys(pager = pages.primary, enabled = paging.keys)
    RisoScaffold(
        paging = paging,
        pagingState = pages,
        topBar = topBar,
        bottomBar = bottomBar,
        primaryPane = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        },
    )
}

/** A list that turns by whole rows, with the device's page buttons too. Put it in a pane that doesn't scroll. */
@Composable
internal fun <T> PagedList(
    items: List<T>,
    itemKey: (T) -> Any,
    paging: RisoPaging,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val state = rememberRisoPagedListState()
    RisoPageKeys(pager = state, enabled = paging.keys)
    RisoPagedColumn(
        items = items,
        itemKey = itemKey,
        modifier = modifier,
        state = state,
        keys = paging.keys,
        itemContent = itemContent,
    )
}
