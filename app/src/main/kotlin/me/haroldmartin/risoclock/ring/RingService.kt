package me.haroldmartin.risoclock.ring

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.clock
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.schedule.ringingNow
import me.haroldmartin.risoclock.settings.Settings
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val NOTIFICATION = 1
private const val HANDOVER = 10_000L
private const val LONGEST_RING = 65 * 60_000L
private const val TAG = "RisoClock:ring"

/** Makes the sound for as long as the schedule says that something rings. It decides nothing itself. */
internal class RingService : LifecycleService() {
    private val lastStart = MutableStateFlow(0)
    private val ringing = MutableStateFlow<RingingNow?>(null)
    private val wakeLock by lazy { newWakeLock() }

    override fun onCreate() {
        super.onCreate()
        wakeLock?.acquire(LONGEST_RING)
        val states = clock.engine.schedule.map { it.ringingNow }.distinctUntilChanged()
        lifecycleScope.launch {
            states.collect { now ->
                ringing.value = now
                follow(now)
            }
        }
        lifecycleScope.launch {
            val settings = clock.settings.settings.catch { emit(Settings()) }
            combine(ringing.filterNotNull(), settings) { now, choices -> now.voice(choices) }
                .distinctUntilChanged()
                .collectLatest { voice -> if (voice != null) play(voice) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        lastStart.value = startId
        // The system insists on this, even when the ring was answered while the service was starting.
        enterForeground(ringNotification(ringing.value ?: RingingNow()))
        ringing.value?.let(::follow)
        // A start by the system after it stopped the app has no intent. Catching up finds out what still rings.
        if (intent == null) lifecycleScope.launch { catchUp() }
        return START_STICKY
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private suspend fun catchUp() {
        clock.engine.catchUp()
        if (clock.engine.problem.value == StoreProblem.CannotRead) follow(RingingNow())
    }

    private fun follow(now: RingingNow) {
        if (now.isQuiet) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            // A start that is still on its way keeps the service.
            stopSelf(lastStart.value)
        } else {
            enterForeground(ringNotification(now))
        }
    }

    // Before Android 14 the library leaves out this type, which those versions don't know.
    @SuppressLint("InlinedApi")
    private fun enterForeground(notification: Notification) {
        try {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            ServiceCompat.startForeground(this, NOTIFICATION, notification, type)
        } catch (error: IllegalStateException) {
            Log.w(TAG, "The service may not run in front", error)
            notifyRinging(notification)
        } catch (error: SecurityException) {
            Log.w(TAG, "The service lacks its permission", error)
            notifyRinging(notification)
        }
    }

    companion object {
        /** Starts the sound. When the system refuses, a notification that opens the ringing page takes its place. */
        fun start(context: Context, ringing: RingingNow) {
            context.newWakeLock()?.acquire(HANDOVER)
            context.createChannels()
            try {
                ContextCompat.startForegroundService(context, Intent(context, RingService::class.java))
            } catch (error: IllegalStateException) {
                Log.w(TAG, "The service may not start from here", error)
                context.notifyRinging(context.ringNotification(ringing))
            }
        }
    }
}

private fun Context.newWakeLock(): PowerManager.WakeLock? =
    getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)

/** Takes away the notification that stood in for the service. The service removes its own. */
internal fun Context.clearRinging() = NotificationManagerCompat.from(this).cancel(NOTIFICATION)

private fun Context.notifyRinging(notification: Notification) =
    notifyIfAllowed(tag = null, id = NOTIFICATION, notification = notification)

/** The notification that opens the ringing page over the lock screen, or offers its buttons above another app. */
internal fun Context.ringNotification(ringing: RingingNow): Notification {
    val open = PendingIntent.getActivity(
        this,
        NOTIFICATION,
        Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val isTimer = ringing.alarms.isEmpty() && ringing.timers.isNotEmpty()
    val label = (ringing.alarms.map { it.label } + ringing.timers.map { it.label }).firstOrNull(String::isNotEmpty)
    val builder = NotificationCompat.Builder(this, RINGING_CHANNEL)
        .setSmallIcon(if (isTimer) R.drawable.ic_timer else R.drawable.ic_alarm)
        .setContentTitle(label ?: getString(if (isTimer) R.string.timer_done else R.string.alarm))
        .setContentText(timeText.time(ZonedDateTime.now()))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setContentIntent(open)
        .setFullScreenIntent(open, true)
    val buttons = if (isTimer) {
        listOf(R.string.stop to RingAction.StopTimers)
    } else {
        listOf(R.string.snooze to RingAction.Snooze, R.string.stop to RingAction.StopAlarms)
    }
    buttons.forEach { (text, action) ->
        builder.addAction(0, getString(text), RingReceiver.intent(context = this, action = action))
    }
    return builder.build()
}
