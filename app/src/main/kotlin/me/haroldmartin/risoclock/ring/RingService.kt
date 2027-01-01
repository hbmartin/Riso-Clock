package me.haroldmartin.risoclock.ring

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.os.SystemClock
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
import me.haroldmartin.risoclock.schedule.Sound
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.schedule.ringingNow
import me.haroldmartin.risoclock.settings.Settings
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val NOTIFICATION = 1
private const val STAND_IN = 2
private const val ALERT_TARGETS = "risoclock.targets"
private const val HANDOVER = 10_000L
private const val LONGEST_RING = 65 * 60_000L
private const val TAG = "RisoClock:ring"

/** Makes the sound for as long as the schedule says that something rings. It decides nothing itself. */
internal class RingService : LifecycleService() {
    private data class Alert(val ringing: RingingNow, val isForeground: Boolean)

    private val lastStart = MutableStateFlow(0)
    private val alert = MutableStateFlow<Alert?>(null)
    private val wakeLock by lazy { newWakeLock() }

    override fun onCreate() {
        super.onCreate()
        wakeLock?.acquire(LONGEST_RING)
        // While playing, also enforce the next deadline locally. Doze may batch the system wake-ups.
        lifecycleScope.launch {
            clock.engine.quietAt.collectLatest { end ->
                if (end != null) {
                    delay(end - SystemClock.elapsedRealtime())
                    catchUp()
                }
            }
        }
        val states = clock.engine.schedule.map { it.ringingNow }.distinctUntilChanged()
        lifecycleScope.launch { states.collect(::follow) }
        lifecycleScope.launch {
            val settings = clock.settings.settings.catch { emit(Settings()) }
            combine(alert.filterNotNull(), settings) { current, choices ->
                when {
                    current.isForeground -> current.ringing.voice(choices)
                    current != alert.value -> null
                    else -> voiceBehind(current.ringing, choices)
                }
            }
                .distinctUntilChanged()
                .collectLatest { voice -> if (voice != null) play(voice) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        lastStart.value = startId
        // The system insists on this, even when the ring was answered while the service was starting.
        val current = alert.value?.ringing
        if (current == null || current.isQuiet) enterForeground(ringNotification(RingingNow()))
        current?.let(::follow)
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

    // The system may cut off sound from the background, so a notification that rings by itself takes the service's
    // place. Where the user would not notice it, the service is all that is left.
    private fun voiceBehind(ringing: RingingNow, choices: Settings): Voice? {
        val standIn = showStandIn(ringing, choices)
        if (standIn == StandIn.Ringing) stopSelf(lastStart.value)
        return ringing.voice(choices).takeIf { standIn == StandIn.Unnoticed }
    }

    private fun follow(now: RingingNow) {
        val isForeground = !now.isQuiet && enterForeground(ringNotification(now))
        alert.value = Alert(now, isForeground)
        if (now.isQuiet) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            // A start that is still on its way keeps the service.
            stopSelf(lastStart.value)
        }
    }

    // Before Android 14 the library leaves out this type, which those versions don't know.
    @SuppressLint("InlinedApi")
    private fun enterForeground(notification: Notification): Boolean =
        try {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            ServiceCompat.startForeground(this, NOTIFICATION, notification, type)
            clearStandIn()
            true
        } catch (error: IllegalStateException) {
            Log.w(TAG, "The service may not run in front", error)
            false
        } catch (error: SecurityException) {
            Log.w(TAG, "The service lacks its permission", error)
            false
        }

    companion object {
        /** Starts the sound. Returns false when the system refuses, and something else has to take its place. */
        fun start(context: Context): Boolean {
            context.newWakeLock()?.acquire(HANDOVER)
            context.createChannels()
            return try {
                ContextCompat.startForegroundService(context, Intent(context, RingService::class.java))
                true
            } catch (error: IllegalStateException) {
                Log.w(TAG, "The service may not start from here", error)
                false
            } catch (error: SecurityException) {
                Log.w(TAG, "The service lacks its permission", error)
                false
            }
        }
    }
}

private fun Context.newWakeLock(): PowerManager.WakeLock? =
    getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)

/** What became of the notification that rings in place of the service. */
internal enum class StandIn {
    /** Something else rings by now, or nothing does, so it was not shown. */
    Stale,

    /** It rings by itself, and nothing else has to. */
    Ringing,

    /** The user would not notice it, because notifications are off or its channel is silenced. */
    Unnoticed,
}

/**
 * Rings in place of the service with a notification that repeats its own sound until it is answered. It opens the
 * ringing page, from where the service may start.
 */
internal fun Context.showStandIn(ringing: RingingNow, settings: Settings): StandIn {
    // A settings update can reach the service after Stop cleared the notification but before follow sees it.
    if (ringing.isQuiet || ringing != clock.engine.ringing) return StandIn.Stale
    val isSilent = ringing.voice(settings)?.sound == Sound.Silent
    val channel = if (isSilent) RINGING_CHANNEL else BACKUP_CHANNEL
    postStandIn(ringing, channel)
    return if (isNoticedOn(channel)) StandIn.Ringing else StandIn.Unnoticed
}

private fun Context.postStandIn(ringing: RingingNow, channel: String) {
    val previous = NotificationManagerCompat.from(this).activeNotifications
        .find { it.tag == null && it.id == STAND_IN }
        ?.notification
    val targets = ringing.targets.joinToString()
    // Android stops an insistent sound on an OnlyAlertOnce update, even if nothing audible changed.
    if (previous?.channelId == channel &&
        previous.extras.getString(ALERT_TARGETS) == targets &&
        previous.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == ringTitle(ringing)
    ) {
        return
    }
    if (previous != null && previous.channelId != channel) clearStandIn()
    val notification = ringNotification(ringing = ringing, channel = channel)
    notification.extras.putString(ALERT_TARGETS, targets)
    notification.flags = notification.flags or Notification.FLAG_INSISTENT
    notifyIfAllowed(tag = null, id = STAND_IN, notification = notification)
}

/** Takes away the notification that stood in for the service. The service removes its own. */
internal fun Context.clearStandIn() = NotificationManagerCompat.from(this).cancel(STAND_IN)

private fun Context.ringTitle(ringing: RingingNow): String =
    ringing.alarms.firstOrNull { it.label.isNotEmpty() }?.label
        ?: ringing.timers.firstOrNull { it.label.isNotEmpty() }?.label
        ?: getString(if (ringing.isTimer) R.string.timer_done else R.string.alarm)

/** The notification that opens the ringing page over the lock screen, or offers its buttons above another app. */
internal fun Context.ringNotification(ringing: RingingNow, channel: String = RINGING_CHANNEL): Notification {
    val open = PendingIntent.getActivity(
        this,
        NOTIFICATION,
        Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val isTimer = ringing.isTimer
    val builder = NotificationCompat.Builder(this, channel)
        .setSmallIcon(if (isTimer) R.drawable.ic_timer else R.drawable.ic_alarm)
        .setContentTitle(ringTitle(ringing))
        .setContentText(timeText.time(ZonedDateTime.now()))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setOnlyAlertOnce(channel != BACKUP_CHANNEL)
        .setContentIntent(open)
        .setFullScreenIntent(open, true)
    val buttons = if (isTimer) {
        listOf(R.string.stop to RingAction.Stop)
    } else {
        listOf(R.string.snooze to RingAction.Snooze, R.string.stop to RingAction.Stop)
    }
    buttons.forEach { (text, action) ->
        builder.addAction(
            0,
            getString(text),
            RingReceiver.intent(context = this, action = action, targets = ringing.targets),
        )
    }
    return builder.build()
}
