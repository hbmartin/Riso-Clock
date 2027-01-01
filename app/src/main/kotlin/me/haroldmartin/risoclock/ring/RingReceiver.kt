@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.ring

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import me.haroldmartin.risoclock.clock
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.withMissedRead
import me.haroldmartin.risoclock.schedule.withSnooze
import me.haroldmartin.risoclock.schedule.withSnoozeEnded
import me.haroldmartin.risoclock.schedule.withStopped
import me.haroldmartin.risoclock.schedule.withTimerReset
import kotlinx.coroutines.launch

/** What a wake-up or a button on a notification asks for. */
internal enum class RingAction { CatchUp, Snooze, Stop, EndSnooze, ReadMissed, ResetTimer }

private const val EXTRA_KEY = "key"

// Put the targets in the intent identity. Updating only extras would retarget older buttons too.
internal fun Collection<String>.asData(): Uri? {
    if (isEmpty()) return null
    val builder = Uri.Builder().scheme("risoclock").authority("answer")
    forEach { builder.appendPath(it) }
    return builder.build()
}

internal val Intent.targets: Set<String> get() = data?.pathSegments.orEmpty().toSet()

internal fun Schedule.after(action: RingAction, key: Int, now: Moment, targets: Set<String>): Schedule = when (action) {
    RingAction.CatchUp -> this
    RingAction.Snooze -> withSnooze(now, targets)
    RingAction.Stop -> withStopped(targets)
    RingAction.EndSnooze -> targets.singleOrNull()?.let { withSnoozeEnded(key, it) } ?: this
    RingAction.ReadMissed -> targets.singleOrNull()?.toLongOrNull()?.let { withMissedRead(key, it) } ?: this
    RingAction.ResetTimer -> resetUnanswered(key, targets)
}

private fun Schedule.resetUnanswered(key: Int, targets: Set<String>): Schedule {
    val state = timers.find { it.id == key }?.state
    return if (state is TimerState.Unanswered && state.end.toString() in targets) withTimerReset(key) else this
}

// The system keeps the device awake until finish() is called, by which time the service holds it awake itself.
private fun BroadcastReceiver.change(
    context: Context,
    action: RingAction,
    key: Int,
    targets: Set<String> = emptySet(),
) {
    val pending = goAsync()
    ProcessLifecycleOwner.get().lifecycleScope.launch {
        try {
            context.clock.engine.change { now -> after(action = action, key = key, now = now, targets = targets) }
        } finally {
            pending?.finish()
        }
    }
}

/** Hears the app's own wake-ups and notification buttons. No other app can reach it. */
internal class RingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = RingAction.entries.find { it.name == intent.action } ?: RingAction.CatchUp
        change(context = context, action = action, key = intent.getIntExtra(EXTRA_KEY, 0), targets = intent.targets)
    }

    companion object {
        fun intent(
            context: Context,
            action: RingAction,
            key: Int = 0,
            request: Int = key,
            targets: Set<String> = emptySet(),
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                request,
                Intent(context, RingReceiver::class.java)
                    .setAction(action.name)
                    .setData(targets.asData())
                    .putExtra(EXTRA_KEY, key),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

/** Hears that the device started, that its clock or time zone changed, or that the app was updated. */
internal class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null) change(context = context, action = RingAction.CatchUp, key = 0)
    }
}
