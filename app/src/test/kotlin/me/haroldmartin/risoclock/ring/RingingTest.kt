package me.haroldmartin.risoclock.ring

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Looper
import android.view.KeyEvent
import androidx.core.content.getSystemService
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch
import me.haroldmartin.risoclock.ClockApp
import me.haroldmartin.risoclock.MainActivity
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.Clockwork
import me.haroldmartin.risoclock.schedule.Missed
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Ring
import me.haroldmartin.risoclock.schedule.RingState
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.Sound
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.ringingNow
import me.haroldmartin.risoclock.schedule.stamp
import me.haroldmartin.risoclock.schedule.withMinuteAdded
import me.haroldmartin.risoclock.schedule.withNewTimer
import me.haroldmartin.risoclock.schedule.withSnooze
import me.haroldmartin.risoclock.schedule.withStopped
import me.haroldmartin.risoclock.schedule.withoutAlarm
import me.haroldmartin.risoclock.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

private const val MINUTE = 60_000L

/** What the schedule makes the device do, on Android's own classes. */
@RunWith(AndroidJUnit4::class)
class RingingTest {
    private val app = ApplicationProvider.getApplicationContext<ClockApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>())
    private val notices = shadowOf(app.getSystemService<NotificationManager>())
    private val audio = shadowOf(app.getSystemService<AudioManager>())
    private val run = Alarm(id = 1, minuteOfDay = 0, weekdays = DayOfWeek.entries.toSet(), label = "Morning run")

    @Before
    fun allowEverything() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val voices = listOf(Voice(Sound.Default, R.raw.fallback_alarm), Voice(Sound.Bundled, R.raw.timer_done))
        voices.flatMap { it.sources(app) }.forEach { source ->
            ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(app, source), ShadowMediaPlayer.MediaInfo(60_000, 1))
        }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ProcessLifecycleOwner.get().lifecycleScope.launch { app.engine.schedule.collect { latest = it } }
    }

    private fun change(edit: Schedule.(Moment) -> Schedule) {
        val change = ProcessLifecycleOwner.get().lifecycleScope.launch { app.engine.change(edit) }
        settle { change.isCompleted }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private var latest = Schedule()

    private fun ringAlarm(age: Long = 0) = change { now ->
        val wall = now.wall.toEpochMilli()
        copy(
            alarms = listOf(run.copy(handled = wall)),
            rings = listOf(Ring(alarmId = 1, due = wall - age, state = RingState.Ringing(now.stamp(-age)))),
            lastId = 1,
        )
    }

    private fun startService(): ServiceController<RingService> =
        Robolectric.buildService(RingService::class.java).create().startCommand(0, 1)

    // The system refuses a service that it started again by itself while the app is in the background.
    private fun startRefusedService(): ServiceController<RingService> {
        val controller = Robolectric.buildService(RingService::class.java)
        shadowOf(controller.get()).setThrowInStartForeground(IllegalStateException("Not from the background"))
        return controller.create().startCommand(0, 1)
    }

    private val Notification?.title get() = this?.extras?.getString(Notification.EXTRA_TITLE)
    private val Notification?.buttons get() = this?.actions.orEmpty().map { it.title.toString() }

    private fun shown(tag: String): Notification? = notices.getNotification(tag, 1)

    private fun setAlarm() = change { now ->
        val local = now.wall.plusMillis(90 * MINUTE).atZone(now.zone)
        val minute = local.hour * 60 + local.minute
        copy(alarms = listOf(run.copy(minuteOfDay = minute, handled = now.wall.toEpochMilli())))
    }

    @Test
    fun theNextAlarmIsTheDevicesAlarmClock() {
        setAlarm()
        assertNotNull(alarms.scheduledAlarms.single().alarmClockInfo)
        change { withoutAlarm(1) }
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun withoutExactTimesTheAlarmStillComes() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        setAlarm()
        val planned = alarms.scheduledAlarms.single()
        assertNull(planned.alarmClockInfo)
        assertTrue(planned.isAllowWhileIdle)
        assertEquals(AlarmManager.RTC_WAKEUP, planned.type)
    }

    @Test
    fun aTimerWakesTheDeviceAndSaysWhenItEnds() {
        change { now -> withNewTimer(length = 5 * MINUTE, now = now) }
        // Any other kind of wake-up may come late when two timers end minutes apart on a sleeping device.
        assertNotNull(alarms.scheduledAlarms.single().alarmClockInfo)
        assertEquals("Timer", shown("running").title)
        change { copy(timers = emptyList()) }
        assertNull(shown("running"))
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun aNotificationComesOnceItIsAllowed() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notices.setNotificationsEnabled(false)
        change { now -> withNewTimer(length = 5 * MINUTE, now = now) }
        assertNull(shown("running"))
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notices.setNotificationsEnabled(true)
        change { this }
        assertEquals("Timer", shown("running").title)
    }

    @Test
    fun aNotificationRingsInPlaceOfTheService() {
        fun standIn(sound: Sound): Notification {
            change { copy(alarms = alarms.map { it.copy(sound = sound) }) }
            app.showStandIn(latest.ringingNow, Settings())
            val shown = notices.allNotifications.single()
            assertTrue(shown.flags and Notification.FLAG_INSISTENT != 0)
            app.clearStandIn()
            assertTrue(notices.allNotifications.isEmpty())
            return shown
        }
        ringAlarm()
        val manager = requireNotNull(app.getSystemService<NotificationManager>())
        val loud = manager.getNotificationChannel(standIn(Sound.Default).channelId)
        assertEquals("android.resource://${app.packageName}/raw/fallback_alarm", loud.sound.toString())
        assertEquals(AudioAttributes.USAGE_ALARM, loud.audioAttributes.usage)
        assertNull(manager.getNotificationChannel(standIn(Sound.Silent).channelId).sound)
    }

    @Test
    fun ringingStartsTheServiceAndStoppingEndsIt() {
        ringAlarm()
        assertEquals(RingService::class.java.name, shadowOf(app).nextStartedService.component?.className)
        val service = shadowOf(startService().get())
        assertEquals("Morning run", service.lastForegroundNotification.title)
        assertEquals(listOf("Snooze", "Stop"), service.lastForegroundNotification.buttons)
        assertFalse(service.isStoppedBySelf)

        change { withStopped(ringingNow.targets) }
        assertTrue(service.isStoppedBySelf)
        assertTrue(service.isForegroundStopped)
    }

    @Test
    fun startingAgainKeepsTheLabel() {
        ringAlarm()
        val controller = startService()
        controller.startCommand(0, 2)
        assertEquals("Morning run", shadowOf(controller.get()).lastForegroundNotification.title)
        assertFalse(shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test
    fun anAnswerThatComesBeforeTheServiceEndsIt() {
        ringAlarm()
        change { withStopped(ringingNow.targets) }
        assertTrue(shadowOf(startService().get()).isStoppedBySelf)
    }

    @Test
    fun aTimerOffersOnlyStop() {
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            copy(timers = listOf(timer.copy(label = "Tea", state = ended(now))), lastId = 1)
        }
        val service = shadowOf(startService().get())
        assertEquals("Tea", service.lastForegroundNotification.title)
        assertEquals(listOf("Stop"), service.lastForegroundNotification.buttons)
        change { withStopped(ringingNow.targets) }
        assertTrue(service.isStoppedBySelf)
    }

    private fun ended(now: Moment) = TimerState.Ringing(now.stamp(-1_000))

    @Test
    fun aSnoozeStaysInViewUntilItEnds() {
        ringAlarm()
        change { now -> withSnooze(now, ringingNow.targets) }
        assertEquals("Morning run", shown("snoozed").title)
        assertEquals(listOf("Stop"), shown("snoozed").buttons)
        val stop = requireNotNull(shown("snoozed")).actions.single().actionIntent
        RingReceiver().onReceive(app, shadowOf(stop).savedIntent)
        settle { latest.rings.isEmpty() }
        assertNull(shown("snoozed"))
    }

    @Test
    fun openingTheAppFromAMissedAlarmClearsIt() {
        change { now ->
            val due = now.wall.toEpochMilli() - 20 * MINUTE
            copy(missed = listOf(Missed(alarmId = 1, due = due, label = "Morning run")))
        }
        val notice = notices.allNotifications.single()
        assertEquals("Missed alarm", notice.title)
        val open = shadowOf(notice.contentIntent).savedIntent
        assertEquals(READ_MISSED, open.component?.className)

        Robolectric.buildActivity(MainActivity::class.java, open).create()
        settle { notices.allNotifications.isEmpty() }
        assertTrue(latest.missed.isEmpty())
    }

    @Test
    fun aButtonOnANotificationReachesTheSchedule() {
        ringAlarm()
        val stop = app.ringNotification(latest.ringingNow).actions.last().actionIntent
        val intent = shadowOf(stop).savedIntent
        RingReceiver().onReceive(app, intent)
        settle { latest.rings.isEmpty() }
    }

    @Test
    fun aSideButtonSnoozes() {
        ringAlarm()
        val page = Robolectric.buildActivity(RingActivity::class.java).setup().get()
        val isPressTaken = page.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP))
        val isReleaseTaken = page.onKeyUp(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP))
        assertTrue(isPressTaken && isReleaseTaken)
        settle { latest.rings.any { it.state is RingState.Snoozed } }
    }

    @Test
    fun refreshingTheBackupKeepsTheLoopAndReplacesOnlyChangedActions() {
        ringAlarm()
        val first = latest.ringingNow
        app.showStandIn(first, Settings())
        val initial = notices.allNotifications.single()
        assertEquals(0, initial.flags and Notification.FLAG_ONLY_ALERT_ONCE)
        initial.extras.putBoolean("marker", true)
        app.showStandIn(first, Settings())
        assertTrue(notices.allNotifications.single().extras.getBoolean("marker"))
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            copy(timers = listOf(timer.copy(state = ended(now))), lastId = timer.id)
        }
        val second = latest.ringingNow
        app.showStandIn(second, Settings())
        val updated = notices.allNotifications.single()
        assertEquals(0, updated.flags and Notification.FLAG_ONLY_ALERT_ONCE)
        assertEquals(first.targets, shadowOf(initial.actions.last().actionIntent).savedIntent.targets)
        assertEquals(second.targets, shadowOf(updated.actions.last().actionIntent).savedIntent.targets)
    }

    @Test
    fun missedNoticesAreIndependentEvenWhenAnAlarmWasMissedTwice() {
        change { now ->
            val due = now.wall.toEpochMilli()
            copy(missed = listOf(Missed(1, due, "First"), Missed(1, due + 1, "Second"), Missed(2, due, "Third")))
        }
        val first = notices.allNotifications.single { it.extras.getString(Notification.EXTRA_TEXT)?.contains("First") == true }
        RingReceiver().onReceive(app, shadowOf(first.deleteIntent).savedIntent)
        settle { latest.missed.size == 2 }
        val second = notices.allNotifications.single { it.extras.getString(Notification.EXTRA_TEXT)?.contains("Second") == true }
        Robolectric.buildActivity(MainActivity::class.java, shadowOf(second.contentIntent).savedIntent).create()
        settle { latest.missed.size == 1 }
        assertEquals("Third", latest.missed.single().label)
    }

    // Files are read and written on other threads, so the main thread keeps working until they are done.
    private fun settle(isDone: () -> Boolean) {
        val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!isDone()) {
            check(System.nanoTime() < limit) { "Nothing happened within five seconds." }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    @Test
    fun theServiceEnforcesTheDeadlineWithoutAnotherWakeUp() {
        ringAlarm(age = 10 * MINUTE - 1_000L)
        val service = shadowOf(startService().get())
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        settle { service.isStoppedBySelf }
        assertTrue(latest.rings.isEmpty())
        assertEquals(1, latest.missed.size)
    }

    @Test
    fun anOldStopButtonCannotSilenceANewerTimer() {
        ringAlarm()
        val stop = app.ringNotification(latest.ringingNow).actions.last().actionIntent
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            copy(timers = listOf(timer.copy(state = ended(now))), lastId = timer.id)
        }
        RingReceiver().onReceive(app, shadowOf(stop).savedIntent)
        settle { latest.rings.isEmpty() }
        assertEquals(2, latest.ringingNow.timers.single().id)
    }

    @Test
    fun dismissingAnOldTimerNoticeCannotResetItsNewCountdown() {
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            val ended = TimerState.Unanswered(now.wall.toEpochMilli())
            copy(timers = listOf(timer.copy(state = ended)), lastId = timer.id)
        }
        val delete = shadowOf(requireNotNull(shown("unanswered")).deleteIntent).savedIntent
        val before = latest
        change { now -> withMinuteAdded(id = 1, now = now) }
        val now = Clockwork("2026-03-10T06:00").now
        val action = RingAction.ResetTimer
        val targets = delete.targets
        assertTrue(before.after(action, 1, now, targets).timers.single().state is TimerState.Paused)
        assertEquals(latest, latest.after(action, 1, now, targets))
    }

    @Test
    fun aSideButtonDuringStartupSnoozesOnlyAlarmsAlreadyDue() {
        val page = Robolectric.buildActivity(RingActivity::class.java).create().get()
        page.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP))
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        change { now ->
            val wall = now.wall.toEpochMilli()
            copy(
                alarms = listOf(run.copy(handled = wall), run.copy(id = 2, handled = wall)),
                rings = listOf(
                    Ring(alarmId = 1, due = wall - MINUTE, state = RingState.Ringing(now.stamp(-MINUTE))),
                    Ring(alarmId = 2, due = wall, state = RingState.Ringing(now.stamp(0))),
                ),
                lastId = 2,
            )
        }
        settle { latest.rings.any { it.state is RingState.Snoozed } }
        assertEquals(listOf(2), latest.ringingNow.alarms.map(Alarm::id))
    }

    @Test
    fun aLateSettingsUpdateCannotBringBackAStoppedNotification() {
        ringAlarm()
        val beforeStop = latest.ringingNow
        assertEquals(StandIn.Ringing, app.showStandIn(beforeStop, Settings()))
        assertEquals("Morning run", notices.allNotifications.single().title)
        change { withStopped(beforeStop.targets) }
        assertTrue(notices.allNotifications.isEmpty())
        assertEquals(StandIn.Stale, app.showStandIn(beforeStop, Settings()))
        assertTrue(notices.allNotifications.isEmpty())
    }

    @Test
    fun aRefusedServiceLeavesTheRingingToItsNotification() {
        ringAlarm()
        val service = shadowOf(startRefusedService().get())
        settle { service.isStoppedBySelf }
        assertEquals(BACKUP_CHANNEL, notices.allNotifications.single().channelId)
        assertNull(audio.lastAudioFocusRequest)
    }

    @Test
    fun aRefusedServiceStillSoundsWhenNotificationsAreOff() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notices.setNotificationsEnabled(false)
        ringAlarm()
        val service = shadowOf(startRefusedService().get())
        settle { audio.lastAudioFocusRequest != null }
        assertFalse(service.isStoppedBySelf)
        assertTrue(notices.allNotifications.isEmpty())
        change { withStopped(ringingNow.targets) }
        assertTrue(service.isStoppedBySelf)
        assertNotNull(audio.lastAbandonedAudioFocusRequest)
    }

    @Test
    fun aBackupThatCannotBeHeardDoesNotCountAsRinging() {
        ringAlarm()
        val backup = requireNotNull(app.getSystemService<NotificationManager>()).getNotificationChannel(BACKUP_CHANNEL)
        assertEquals(StandIn.Ringing, app.showStandIn(latest.ringingNow, Settings()))
        backup.importance = NotificationManager.IMPORTANCE_LOW
        assertEquals(StandIn.Unnoticed, app.showStandIn(latest.ringingNow, Settings()))
        // It stays in view for its buttons and the way to the ringing page.
        assertEquals(BACKUP_CHANNEL, notices.allNotifications.single().channelId)
        backup.importance = NotificationManager.IMPORTANCE_HIGH
        assertEquals(StandIn.Ringing, app.showStandIn(latest.ringingNow, Settings()))
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notices.setNotificationsEnabled(false)
        assertEquals(StandIn.Unnoticed, app.showStandIn(latest.ringingNow, Settings()))
    }

    @Test
    @Config(sdk = [31, 32])
    fun exactAccessCanBeLostWhileOnlyAnAutoStopIsPending() {
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            copy(timers = listOf(timer.copy(state = ended(now))), lastId = timer.id)
        }
        val stops = alarms.scheduledAlarms
        assertEquals(2, stops.size)
        assertTrue(stops.all { it.getType() == AlarmManager.ELAPSED_REALTIME_WAKEUP && it.isAllowWhileIdle })
        assertEquals(1, stops.map { it.triggerAtMs }.distinct().size)
        assertEquals(1, stops.count { it.windowLengthMs == 0L })
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        change { this }
        assertTrue(alarms.scheduledAlarms.single().windowLengthMs != 0L)
        change { withStopped(ringingNow.targets) }
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun aBackupRefreshesItsTitleWithoutChangingItsActions() {
        ringAlarm()
        app.showStandIn(latest.ringingNow, Settings())
        val first = notices.allNotifications.single()
        change { copy(alarms = alarms.map { it.copy(label = "New label") }) }
        app.showStandIn(latest.ringingNow, Settings())
        val updated = notices.allNotifications.single()
        assertEquals("New label", updated.title)
        assertEquals(first.actions.last().actionIntent, updated.actions.last().actionIntent)
    }

    @Test
    fun aTimerWithAnUnknownDeadlineOmitsTheEndTime() {
        change { now ->
            val timer = withNewTimer(length = MINUTE, now = now).timers.single()
            copy(timers = listOf(timer.copy(state = TimerState.Unanswered(0))), lastId = timer.id)
        }
        val notice = requireNotNull(shown("unanswered"))
        assertEquals(app.getString(R.string.timer_done), notice.extras.getString(Notification.EXTRA_TEXT))
    }
}
