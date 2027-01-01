package me.haroldmartin.risoclock.ring

import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import me.haroldmartin.risoclock.MainActivity
import me.haroldmartin.risoclock.schedule.Wanted

private const val RING_REQUEST = 1
private const val QUIET_REQUEST = 2
private const val SHOW_REQUEST = 3
private const val RING_BACKUP_REQUEST = 4
private const val QUIET_BACKUP_REQUEST = 5

/** Whether the app may wake the device at an exact time. Always so from Android 13. */
internal val Context.isExactWakingAllowed: Boolean
    get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true

/** Asks the system to wake the app: once for what rings next, once for the end of what rings now. */
internal class WakeUps(private val context: Context) {
    private val manager = context.getSystemService<AlarmManager>()

    fun arrange(wanted: Wanted) {
        try {
            arrange(wanted, context.isExactWakingAllowed)
        } catch (_: SecurityException) {
            // Exact access may have been revoked between the check and the call.
            arrange(wanted, isExact = false)
        }
    }

    private fun arrange(wanted: Wanted, isExact: Boolean) {
        val ring = wakeIntent(RING_REQUEST)
        val quiet = wakeIntent(QUIET_REQUEST)
        // Android 12 kills the process when exact access is revoked. Only an already armed
        // inexact wake-up can catch up without waiting for another app launch.
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2) {
            val deadlines = wanted.takeIf { isExact }
            backup(RING_BACKUP_REQUEST, AlarmManager.RTC_WAKEUP, deadlines?.ringAt)
            backup(QUIET_BACKUP_REQUEST, AlarmManager.ELAPSED_REALTIME_WAKEUP, deadlines?.quietAt)
        }
        when {
            wanted.ringAt == null -> manager?.cancel(ring)
            isExact -> wakeToRing(at = wanted.ringAt, intent = ring)
            else -> manager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wanted.ringAt, ring)
        }
        val elapsed = AlarmManager.ELAPSED_REALTIME_WAKEUP
        when {
            wanted.quietAt == null -> manager?.cancel(quiet)
            isExact -> manager?.setExactAndAllowWhileIdle(elapsed, wanted.quietAt, quiet)
            else -> manager?.setAndAllowWhileIdle(elapsed, wanted.quietAt, quiet)
        }
    }

    private fun backup(request: Int, type: Int, at: Long?) {
        val intent = wakeIntent(request)
        if (at == null) {
            manager?.cancel(intent)
        } else {
            manager?.setAndAllowWhileIdle(type, at, intent)
        }
    }

    // The system treats this as the user's next alarm: it shows it and wakes up fully some time before it. Timers go
    // this way too. A sleeping device holds back every other kind of wake-up when several come within minutes.
    private fun wakeToRing(at: Long, intent: PendingIntent) {
        val show = PendingIntent.getActivity(
            context,
            SHOW_REQUEST,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager?.setAlarmClock(AlarmClockInfo(at, show), intent)
    }

    private fun wakeIntent(request: Int): PendingIntent =
        RingReceiver.intent(context = context, action = RingAction.CatchUp, request = request)
}
