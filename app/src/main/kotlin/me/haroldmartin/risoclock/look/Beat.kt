package me.haroldmartin.risoclock.look

import android.content.Context
import android.os.SystemClock
import android.provider.Settings.Global
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import me.haroldmartin.risoclock.schedule.Moment
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

// The smallest wait, so that a value that changes just now is seen after it changed.
private const val MARGIN = 5L

private fun Context.moment() = Moment(
    wall = Instant.now(),
    elapsed = SystemClock.elapsedRealtime(),
    boot = Global.getInt(contentResolver, Global.BOOT_COUNT, 0),
    zone = ZoneId.systemDefault(),
)

/**
 * The present moment for a page that counts. It moves on only when [nextChange] says that something on the page will
 * look different, in that many milliseconds. When that is null, or the page is hidden, nothing happens.
 */
@Composable
internal fun <T> rememberBeat(counted: T, nextChange: T.(Moment) -> Long?): Moment {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var moment by remember(counted) { mutableStateOf(context.moment()) }
    LaunchedEffect(counted, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            moment = context.moment()
            generateSequence { counted.nextChange(moment) }.forEach { wait ->
                delay(wait + MARGIN)
                moment = context.moment()
            }
        }
    }
    return moment
}
