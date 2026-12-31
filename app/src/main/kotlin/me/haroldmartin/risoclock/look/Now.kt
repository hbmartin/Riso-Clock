package me.haroldmartin.risoclock.look

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart

// A little past the minute, in case a sleep ends early.
private const val MARGIN = 20L

/** The present minute. It changes on the minute, or when the clock or time zone does, and rests while hidden. */
@Composable
internal fun rememberNow(): ZonedDateTime {
    // The app outlives a turn of the device. A page that is gone has already lost its receivers.
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableStateOf(currentMinute()) }
    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            context.clockChanges().onStart { emit(Unit) }.collectLatest {
                while (true) {
                    now = currentMinute()
                    val next = now.plusMinutes(1)
                    delay(ChronoUnit.MILLIS.between(ZonedDateTime.now(), next).coerceAtLeast(0) + MARGIN)
                }
            }
        }
    }
    return now
}

private fun currentMinute(): ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()).truncatedTo(ChronoUnit.MINUTES)

// Emits when the user or the network sets the clock or the time zone.
private fun Context.clockChanges(): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter(Intent.ACTION_TIME_CHANGED).apply { addAction(Intent.ACTION_TIMEZONE_CHANGED) }
    ContextCompat.registerReceiver(this@clockChanges, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    awaitClose { unregisterReceiver(receiver) }
}
