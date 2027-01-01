package me.haroldmartin.risoclock.ring

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import me.haroldmartin.risoclock.MainActivity
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.schedule.Notice
import me.haroldmartin.risoclock.schedule.hasWallTime
import me.haroldmartin.risoclock.schedule.target
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

private const val STATUS_CHANNEL = "status"
private const val MISSED_CHANNEL = "missed"
internal const val RINGING_CHANNEL = "ringing"

/** For the notification that has to make the sound itself because the service may not run. */
internal const val BACKUP_CHANNEL = "backup"

private const val SNOOZED_TAG = "snoozed"
private const val MISSED_TAG = "missed-alarm"
private const val RUNNING_TAG = "running"
private const val UNANSWERED_TAG = "unanswered"

private val Notice.tag: String
    get() = when (this) {
        is Notice.Snoozed -> SNOOZED_TAG
        is Notice.MissedAlarm -> "$MISSED_TAG/$due"
        is Notice.RunningTimer -> RUNNING_TAG
        is Notice.UnansweredTimer -> UNANSWERED_TAG
    }

/** The device's way to write a time, for text outside the app's own pages. */
internal val Context.timeText: TimeText
    get() = TimeText(
        locale = resources.configuration.locales[0] ?: Locale.getDefault(),
        is24Hour = android.text.format.DateFormat.is24HourFormat(this),
    )

internal fun Context.createChannels() {
    val channels = listOf(
        Triple(RINGING_CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH, R.string.channel_ringing),
        Triple(MISSED_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_missed),
        Triple(STATUS_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW, R.string.channel_status),
    ).map { (id, importance, name) ->
        // The service makes the sound, so the notification itself stays quiet.
        NotificationChannelCompat.Builder(id, importance).setName(getString(name)).setSound(null, null).build()
    }
    NotificationManagerCompat.from(this).createNotificationChannelsCompat(channels + backupChannel())
}

private fun Context.backupChannel(): NotificationChannelCompat {
    // The system keeps this address, and the number of a resource changes from version to version.
    val id = R.raw.fallback_alarm
    val path = "${resources.getResourceTypeName(id)}/${resources.getResourceEntryName(id)}"
    val sound = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$path".toUri()
    val asAlarm = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    return NotificationChannelCompat.Builder(BACKUP_CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
        .setName(getString(R.string.channel_backup))
        .setSound(sound, asAlarm)
        .setVibrationEnabled(true)
        .build()
}

internal val Context.areNoticesAllowed: Boolean
    get() = NotificationManagerCompat.from(this).areNotificationsEnabled()

// The name of the permission is part of the app, and before Android 13 the library looks at the app's switch instead.
@SuppressLint("InlinedApi")
internal fun Context.notifyIfAllowed(tag: String?, id: Int, notification: Notification) {
    val permission = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
    if (permission == PackageManager.PERMISSION_GRANTED) {
        NotificationManagerCompat.from(this).notify(tag, id, notification)
    }
}

/**
 * Whether a notification on this channel reaches the user. The backup channel must also still make its sound, which
 * the user can take away in the system's settings.
 */
internal fun Context.isNoticedOn(channel: String): Boolean {
    val current = NotificationManagerCompat.from(this).getNotificationChannelCompat(channel)
    val importance = current?.importance ?: NotificationManagerCompat.IMPORTANCE_NONE
    val isEnough = if (channel == BACKUP_CHANNEL) {
        importance >= NotificationManagerCompat.IMPORTANCE_DEFAULT && current?.sound != null
    } else {
        importance > NotificationManagerCompat.IMPORTANCE_NONE
    }
    return areNoticesAllowed && isEnough
}

/**
 * The way into the app from the notification about a missed alarm, which is then gone. Another app can't start this
 * alias of the main page, so it can't take the notification away.
 */
internal const val READ_MISSED = "me.haroldmartin.risoclock.ReadMissed"

private fun Context.openApp(missed: Notice.MissedAlarm? = null): PendingIntent = PendingIntent.getActivity(
    this,
    missed?.key ?: 0,
    Intent(Intent.ACTION_VIEW).apply {
        if (missed == null) {
            setClass(this@openApp, MainActivity::class.java)
        } else {
            setClassName(this@openApp, READ_MISSED)
            data = listOf(missed.key.toString(), missed.due.toString()).asData()
        }
    },
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** Keeps the quiet notifications in step with the schedule. They say when something ends and never count. */
internal class Notices(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val shown = MutableStateFlow<List<Notice>?>(null)

    fun show(notices: List<Notice>) {
        val before = shown.value
        val kept = notices.map { it.tag to it.key }
        // Another process of this app may have left some behind, so look at what is really there the first time.
        val present = before?.map { it.tag to it.key }
            ?: manager.activeNotifications.mapNotNull { entry -> entry.tag?.let { it to entry.id } }
        present.filter { (tag, _) -> tag.substringBefore('/') in ownTags }.filter { it !in kept }
            .forEach { (tag, key) -> manager.cancel(tag, key) }
        notices.filter { it !in before.orEmpty() }.forEach(::post)
        // Without permission nothing was shown, so all of it is due once the user gives it.
        shown.value = notices.takeIf { context.areNoticesAllowed }
    }

    private fun post(notice: Notice) {
        context.createChannels()
        context.notifyIfAllowed(tag = notice.tag, id = notice.key, notification = context.build(notice))
    }
}

private val ownTags = setOf(SNOOZED_TAG, MISSED_TAG, RUNNING_TAG, UNANSWERED_TAG)

private fun Context.build(notice: Notice): Notification {
    val zone = ZoneId.systemDefault()
    fun time(millis: Long) = timeText.time(millis = millis, zone = zone)
    fun action(label: Int, action: RingAction) = NotificationCompat.Action(
        0,
        getString(label),
        RingReceiver.intent(
            context = this,
            action = action,
            key = notice.key,
            targets = if (notice is Notice.Snoozed) setOf(notice.until.target) else emptySet(),
        ),
    )
    val builder = NotificationCompat.Builder(this, if (notice.isMiss) MISSED_CHANNEL else STATUS_CHANNEL)
        .setSmallIcon(if (notice.isAlarm) R.drawable.ic_alarm else R.drawable.ic_timer)
        .setContentIntent(openApp())
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
    return when (notice) {
        is Notice.Snoozed -> builder.setOngoing(true)
            .setContentTitle(notice.label.ifEmpty { getString(R.string.alarm) })
            .setContentText(getString(R.string.snoozed_until, time(notice.until.wall)))
            .addAction(action(label = R.string.stop, action = RingAction.EndSnooze))

        is Notice.MissedAlarm -> builder.setAutoCancel(true)
            .setContentIntent(openApp(notice))
            .setContentTitle(getString(R.string.missed_alarm))
            .setContentText(listOf(time(notice.due), notice.label).filter(String::isNotEmpty).joinToString(" · "))
            .setDeleteIntent(
                RingReceiver.intent(
                    context = this,
                    action = RingAction.ReadMissed,
                    key = notice.key,
                    targets = setOf(notice.due.toString()),
                ),
            )

        is Notice.RunningTimer -> builder.setOngoing(true)
            .setContentTitle(notice.label.ifEmpty { getString(R.string.timer) })
            .setContentText(getString(R.string.ends_at, time(notice.end)))

        is Notice.UnansweredTimer -> builder.setAutoCancel(true)
            .setContentTitle(notice.label.ifEmpty { getString(R.string.timer) })
            .setContentText(
                if (hasWallTime(notice.end)) {
                    getString(R.string.ended_at, time(notice.end))
                } else {
                    getString(R.string.timer_done)
                },
            )
            .setDeleteIntent(
                RingReceiver.intent(
                    context = this,
                    action = RingAction.ResetTimer,
                    key = notice.key,
                    targets = setOf(notice.end.toString()),
                ),
            )
    }.build()
}

private val Notice.isMiss: Boolean get() = this is Notice.MissedAlarm || this is Notice.UnansweredTimer
private val Notice.isAlarm: Boolean get() = this is Notice.MissedAlarm || this is Notice.Snoozed
