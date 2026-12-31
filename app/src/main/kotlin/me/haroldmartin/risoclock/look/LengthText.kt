package me.haroldmartin.risoclock.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import me.haroldmartin.risoclock.R

private const val MINUTES_PER_HOUR = 60

/** "8 h", "30 min" or "5 h 30 min". */
@Composable
@ReadOnlyComposable
internal fun lengthOf(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(R.string.length_minutes, rest)
        rest == 0 -> stringResource(R.string.length_hours, hours)
        else -> stringResource(R.string.length_hours_minutes, hours, rest)
    }
}
