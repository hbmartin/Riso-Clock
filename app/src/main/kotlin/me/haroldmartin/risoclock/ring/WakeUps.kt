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

/** Whether the app may wake the device at an exact time. Always so from Android 13. */
internal val Context.isExactWakingAllowed: Boolean
    get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true

/** Asks the system to wake the app: once for what rings next, once for the end of what rings now. */
internal class WakeUps(private val context: Context) {
    private val manager = context.getSystemService<AlarmManager>()

    fun arrange(wanted: Wanted) {
        val ring = wakeIntent(RING_REQUEST)
        val quiet = wakeIntent(QUIET_REQUEST)
        if (wanted.ringAt == null) manager?.cancel(ring) else wakeToRing(at = wanted.ringAt, intent = ring)
        if (wanted.quietAt == null) manager?.cancel(quiet) else wakeToEnd(at = wanted.quietAt, intent = quiet)
    }

    // The system treats this as the user's next alarm: it shows it and wakes up fully some time before it. Timers go
    // this way too. A sleeping device holds back every other kind of wake-up when several come within minutes.
    private fun wakeToRing(at: Long, intent: PendingIntent) {
        if (context.isExactWakingAllowed) {
            val show = PendingIntent.getActivity(
                context,
                SHOW_REQUEST,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            manager?.setAlarmClock(AlarmClockInfo(at, show), intent)
        } else {
            manager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    private fun wakeToEnd(at: Long, intent: PendingIntent) {
        if (context.isExactWakingAllowed) {
            manager?.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent)
        } else {
            manager?.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent)
        }
    }

    private fun wakeIntent(request: Int): PendingIntent =
        RingReceiver.intent(context = context, action = RingAction.CatchUp, request = request)
}
