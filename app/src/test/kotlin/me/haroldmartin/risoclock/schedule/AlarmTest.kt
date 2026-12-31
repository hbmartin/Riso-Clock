package me.haroldmartin.risoclock.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmTest {
    private val everyDay = DayOfWeek.entries.toSet()
    private val workdays = everyDay - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY

    private fun Clockwork.set(alarm: Alarm) = change { now -> withAlarm(alarm, now) }

    private val Clockwork.isRinging get() = !schedule.ringingNow.isQuiet

    @Test
    fun aOneTimeAlarmTakesTheNextTimeItsHourComesRound() {
        val today = Clockwork("2026-03-10T06:00")
        today.set(Alarm(minuteOfDay = at(7)))
        assertEquals("2026-03-10T07:00", today.nextAlarm())

        val tomorrow = Clockwork("2026-03-10T07:00")
        tomorrow.set(Alarm(minuteOfDay = at(7)))
        assertEquals("2026-03-11T07:00", tomorrow.nextAlarm())
        assertFalse(tomorrow.isRinging)
    }

    @Test
    fun aDateInThePastMovesToTheNextDay() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), date = LocalDate.parse("2026-03-01").toEpochDay()))
        assertEquals("2026-03-10T07:00", clock.nextAlarm())
        clock.set(Alarm(id = 1, minuteOfDay = at(7), date = LocalDate.parse("2026-12-24").toEpochDay()))
        assertEquals("2026-12-24T07:00", clock.nextAlarm())
    }

    @Test
    fun aOneTimeAlarmRingsAndSwitchesItselfOffWhenStopped() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.passUntil("2026-03-10T06:59")
        assertFalse(clock.isRinging)
        clock.passUntil("2026-03-10T07:00")
        assertTrue(clock.isRinging)
        assertTrue(clock.schedule.alarms.single().isEnabled)
        clock.change { withRingingStopped() }
        assertFalse(clock.isRinging)
        assertFalse(clock.schedule.alarms.single().isEnabled)
        assertNull(clock.nextAlarm())
    }

    @Test
    fun aRepeatingAlarmKeepsToItsDays() {
        val clock = Clockwork("2026-03-13T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = workdays))
        assertEquals("2026-03-13T07:00", clock.nextAlarm())
        clock.passUntil("2026-03-13T07:00")
        clock.change { withRingingStopped() }
        assertEquals("2026-03-16T07:00", clock.nextAlarm())
        assertTrue(clock.schedule.alarms.single().isEnabled)
    }

    @Test
    fun skippingSitsOutOneDay() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.change { now -> withSkipped(1, true, now) }
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
        clock.passUntil("2026-03-10T12:00")
        assertFalse(clock.isRinging)
        assertTrue(clock.schedule.missed.isEmpty())
        clock.change { now -> withSkipped(1, true, now) }
        assertEquals("2026-03-12T07:00", clock.nextAlarm())
        clock.change { now -> withSkipped(1, false, now) }
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
    }

    @Test
    fun takingBackASkipAfterItsTimeRingsNothing() {
        listOf("2026-03-10T07:05", "2026-03-10T09:00").forEach { later ->
            val clock = Clockwork("2026-03-10T06:00")
            clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
            clock.change { now -> withSkipped(1, true, now) }
            clock.passUntil(later)
            assertNull(clock.schedule.alarms.single().skipped)
            clock.change { now -> withSkipped(1, false, now) }
            assertFalse(clock.isRinging)
            assertTrue(clock.schedule.missed.isEmpty())
            assertEquals("2026-03-11T07:00", clock.nextAlarm())
        }
    }

    @Test
    fun aSkippedWeeklyAlarmComesBackAWeekLater() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = setOf(DayOfWeek.TUESDAY)))
        clock.change { now -> withSkipped(1, true, now) }
        assertEquals("2026-03-17T07:00", clock.nextAlarm())
        clock.passUntil("2026-03-17T07:00")
        assertTrue(clock.isRinging)
        assertNull(clock.schedule.alarms.single().skipped)
    }

    @Test
    fun alarmsInTheSameMinuteRingOnceAndAreAnsweredTogether() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), snoozeMinutes = 10))
        clock.set(Alarm(minuteOfDay = at(7), snoozeMinutes = 5, weekdays = everyDay))
        clock.passUntil("2026-03-10T07:00")
        assertEquals(2, clock.schedule.ringingNow.alarms.size)
        clock.change { now -> withSnooze(now) }
        assertFalse(clock.isRinging)
        clock.pass(5.minutes)
        assertEquals(2, clock.schedule.ringingNow.alarms.size)
        clock.change { withRingingStopped() }
        assertFalse(clock.isRinging)
        assertTrue(clock.schedule.rings.isEmpty())
    }

    @Test
    fun aSecondTapDoesNothing() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.passUntil("2026-03-10T07:00")
        val snoozed = clock.change { now -> withSnooze(now) }
        clock.pass(2.seconds)
        assertEquals(snoozed.rings, clock.change { now -> withSnooze(now) }.rings)
        assertEquals(snoozed.rings, clock.change { withRingingStopped() }.rings)
        clock.change { withSnoozeEnded(1) }
        assertTrue(clock.schedule.rings.isEmpty())
        assertFalse(clock.schedule.alarms.single().isEnabled)
    }

    @Test
    fun anUnansweredAlarmGivesUpAndSaysSo() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), label = "Train"))
        clock.passUntil("2026-03-10T07:00")
        clock.pass(9.minutes + 59.seconds)
        assertTrue(clock.isRinging)
        clock.pass(1.seconds)
        assertFalse(clock.isRinging)
        assertEquals("Train", clock.schedule.missed.single().label)
        assertFalse(clock.schedule.alarms.single().isEnabled)
        assertTrue(clock.schedule.wanted(clock.now).notices.single() is Notice.MissedAlarm)
        clock.change { withMissedRead() }
        assertTrue(clock.schedule.wanted(clock.now).notices.isEmpty())
    }

    @Test
    fun aDeviceThatStartsJustAfterTheTimeStillRings() {
        val clock = Clockwork("2026-03-10T06:50")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.restart(downFor = 15.minutes)
        assertTrue(clock.isRinging)
        assertTrue(clock.schedule.missed.isEmpty())
    }

    @Test
    fun aDeviceThatWasOffForDaysReportsOnlyTheLatestMiss() {
        val clock = Clockwork("2026-03-10T06:50")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.restart(downFor = 72.hours)
        assertFalse(clock.isRinging)
        val latest = java.time.Instant.ofEpochMilli(clock.schedule.missed.single().due).atZone(clock.now.zone)
        assertEquals("2026-03-12T07:00", latest.toLocalDateTime().toString())
        assertEquals("2026-03-13T07:00", clock.nextAlarm())
    }

    @Test
    fun ringingAndSnoozingSurviveARestart() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.passUntil("2026-03-10T07:00")
        clock.restart(downFor = 2.minutes)
        assertTrue(clock.isRinging)
        clock.pass(8.minutes)
        assertFalse(clock.isRinging)

        val other = Clockwork("2026-03-10T06:00")
        other.set(Alarm(minuteOfDay = at(7)))
        other.passUntil("2026-03-10T07:00")
        other.change { now -> withSnooze(now) }
        other.restart(downFor = 4.minutes)
        assertFalse(other.isRinging)
        assertEquals("2026-03-10T07:10", other.nextAlarm())
        other.pass(6.minutes)
        assertTrue(other.isRinging)
    }

    @Test
    fun aTimeTheClocksSkipMovesWithThem() {
        val clock = Clockwork("2026-03-28T12:00")
        clock.set(Alarm(minuteOfDay = at(2, 30), weekdays = everyDay))
        assertEquals("2026-03-29T03:30", clock.nextAlarm())
        clock.passUntil("2026-03-29T03:30")
        assertTrue(clock.isRinging)
        clock.change { withRingingStopped() }
        assertEquals("2026-03-30T02:30", clock.nextAlarm())
    }

    @Test
    fun aTimeTheClocksRepeatRingsOnce() {
        val clock = Clockwork("2026-10-24T12:00")
        clock.set(Alarm(minuteOfDay = at(2, 30), weekdays = everyDay))
        clock.pass(13.hours + 30.minutes)
        assertFalse(clock.isRinging)
        clock.pass(1.hours)
        assertTrue(clock.isRinging)
        clock.change { withRingingStopped() }
        clock.pass(1.hours)
        assertFalse(clock.isRinging)
        assertEquals("2026-10-26T02:30", clock.nextAlarm())
    }

    @Test
    fun alarmsFollowTheTravelerAndCityAlarmsStay() {
        val clock = Clockwork("2026-03-10T12:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.travel("America/New_York")
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
        clock.change { withoutAlarm(1) }
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay, city = CityClock("C1", "Europe/Berlin")))
        // New York changed its clocks on 8 March and Berlin has not yet, so they are five hours apart.
        assertEquals("2026-03-11T02:00", clock.nextAlarm())
        clock.travel("Asia/Tokyo")
        assertEquals("2026-03-11T15:00", clock.nextAlarm())
    }

    @Test
    fun turningTheClockBackBringsTheAlarmBack() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.passUntil("2026-03-10T07:00")
        clock.change { withRingingStopped() }
        clock.setClock("2026-03-10T06:30")
        assertEquals("2026-03-10T07:00", clock.nextAlarm())
        clock.passUntil("2026-03-10T07:00")
        assertTrue(clock.isRinging)
    }

    @Test
    fun aSmallCorrectionDoesNotRingTwice() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.passUntil("2026-03-10T07:00")
        clock.change { withRingingStopped() }
        clock.setClock("2026-03-10T06:59:40")
        clock.pass(30.seconds)
        assertFalse(clock.isRinging)
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
    }

    @Test
    fun aDeviceThatLostItsClockWaitsForIt() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.passUntil("2026-03-10T07:00")
        clock.change { withRingingStopped() }
        clock.setClock("1970-01-02T00:00")
        clock.setClock("2026-03-10T12:00")
        assertTrue(clock.schedule.missed.isEmpty())
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
    }

    @Test
    fun switchingOffOrDeletingEndsASnooze() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.passUntil("2026-03-10T07:00")
        clock.change { now -> withSnooze(now) }
        clock.change { now -> withSwitched(1, false, now) }
        assertNull(clock.nextAlarm())
        clock.change { now -> withSwitched(1, true, now) }
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
        val deleted = clock.schedule.alarms.single()
        clock.change { withoutAlarm(1) }
        assertNull(clock.nextAlarm())
        clock.change { now -> withRestored(deleted, now) }
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
    }

    @Test
    fun askingAgainChangesNothing() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        clock.passUntil("2026-03-10T07:01")
        val once = clock.schedule
        assertEquals(once, once.settled(clock.now))
        assertEquals(once.wanted(clock.now), once.settled(clock.now).wanted(clock.now))
    }
}
