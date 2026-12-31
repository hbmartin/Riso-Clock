package me.haroldmartin.risoclock.ring

import me.haroldmartin.risoclock.settings.Settings
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.schedule.Sound
import android.media.AudioAttributes
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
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
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.Missed
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Ring
import me.haroldmartin.risoclock.schedule.RingState
import me.haroldmartin.risoclock.schedule.Schedule
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.stamp
import me.haroldmartin.risoclock.schedule.withNewTimer
import me.haroldmartin.risoclock.schedule.withRingingStopped
import me.haroldmartin.risoclock.schedule.withSnooze
import me.haroldmartin.risoclock.schedule.withTimersStopped
import me.haroldmartin.risoclock.schedule.withoutAlarm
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
import org.robolectric.shadows.ShadowAlarmManager

private const val MINUTE = 60_000L

/** What the schedule makes the device do, on Android's own classes. */
@RunWith(AndroidJUnit4::class)
class RingingTest {
    private val app = ApplicationProvider.getApplicationContext<ClockApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>())
    private val notices = shadowOf(app.getSystemService<NotificationManager>())
    private val run = Alarm(id = 1, minuteOfDay = 0, weekdays = DayOfWeek.entries.toSet(), label = "Morning run")

    @Before
    fun allowEverything() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ProcessLifecycleOwner.get().lifecycleScope.launch { app.engine.schedule.collect { latest = it } }
    }

    private fun change(edit: Schedule.(Moment) -> Schedule) {
        val change = ProcessLifecycleOwner.get().lifecycleScope.launch { app.engine.change(edit) }
        settle { change.isCompleted }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private var latest = Schedule()

    private fun ringAlarm() = change { now ->
        val wall = now.wall.toEpochMilli()
        copy(
            alarms = listOf(run.copy(handled = wall)),
            rings = listOf(Ring(alarmId = 1, due = wall, state = RingState.Ringing(now.stamp()))),
            lastId = 1,
        )
    }

    private fun startService(): ServiceController<RingService> =
        Robolectric.buildService(RingService::class.java).create().startCommand(0, 1)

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
            app.showStandIn(ringing = RingingNow(alarms = listOf(run.copy(sound = sound))), settings = Settings())
            val shown = notices.allNotifications.single()
            assertTrue(shown.flags and Notification.FLAG_INSISTENT != 0)
            app.clearStandIn()
            assertTrue(notices.allNotifications.isEmpty())
            return shown
        }
        app.createChannels()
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

        change { withRingingStopped() }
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
        change { withRingingStopped() }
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
        change { withTimersStopped() }
        assertTrue(service.isStoppedBySelf)
    }

    private fun ended(now: Moment) = TimerState.Ringing(now.stamp(-1_000))

    @Test
    fun aSnoozeStaysInViewUntilItEnds() {
        ringAlarm()
        change { now -> withSnooze(now) }
        assertEquals("Morning run", shown("snoozed").title)
        assertEquals(listOf("Stop"), shown("snoozed").buttons)
        change { now -> after(action = RingAction.EndSnooze, key = 1, now = now) }
        assertNull(shown("snoozed"))
    }

    @Test
    fun openingTheAppFromAMissedAlarmClearsIt() {
        change { now ->
            val due = now.wall.toEpochMilli() - 20 * MINUTE
            copy(missed = listOf(Missed(alarmId = 1, due = due, label = "Morning run")))
        }
        assertEquals("Missed alarm", shown("missed-alarm").title)
        val open = shadowOf(shown("missed-alarm")?.contentIntent).savedIntent
        assertEquals(READ_MISSED, open.component?.className)

        Robolectric.buildActivity(MainActivity::class.java, open).create()
        settle { shown("missed-alarm") == null }
        assertTrue(latest.missed.isEmpty())
    }

    @Test
    fun aButtonOnANotificationReachesTheSchedule() {
        ringAlarm()
        val intent = Intent(app, RingReceiver::class.java).setAction(RingAction.StopAlarms.name)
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

    // Files are read and written on other threads, so the main thread keeps working until they are done.
    private fun settle(isDone: () -> Boolean) {
        val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!isDone()) {
            check(System.nanoTime() < limit) { "Nothing happened within five seconds." }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }
}
