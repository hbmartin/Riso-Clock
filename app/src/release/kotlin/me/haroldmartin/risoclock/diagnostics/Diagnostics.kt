package me.haroldmartin.risoclock.diagnostics

import androidx.compose.runtime.Composable
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.AppState

@Composable
internal fun Diagnostics(
    @Suppress("UNUSED_PARAMETER") state: AppState,
    @Suppress("UNUSED_PARAMETER") actions: AppActions,
    content: @Composable (@Composable () -> Unit) -> Unit,
) {
    content {}
}
