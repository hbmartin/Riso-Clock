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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { now -> withSnooze(now, ringingNow.targets) }
        assertFalse(clock.isRinging)
        clock.pass(5.minutes)
        assertEquals(2, clock.schedule.ringingNow.alarms.size)
        clock.change { withStopped(ringingNow.targets) }
        assertFalse(clock.isRinging)
        assertTrue(clock.schedule.rings.isEmpty())
    }

    @Test
    fun aSecondTapDoesNothing() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.passUntil("2026-03-10T07:00")
        val snoozed = clock.change { now -> withSnooze(now, ringingNow.targets) }
        clock.pass(2.seconds)
        assertEquals(snoozed.rings, clock.change { now -> withSnooze(now, ringingNow.targets) }.rings)
        assertEquals(snoozed.rings, clock.change { withStopped(ringingNow.targets) }.rings)
        clock.change { withSnoozeEnded(1, requireNotNull(rings.single().snoozedUntil).target) }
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
        clock.change { withMissedRead(1, missed.single().due) }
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
        other.change { now -> withSnooze(now, ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { withStopped(ringingNow.targets) }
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
        clock.change { now -> withSnooze(now, ringingNow.targets) }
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

    @Test
    fun anAnswerBelongsToWhatWasRingingWhenTheGestureBegan() {
        val clock = Clockwork("2026-03-10T06:59")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.set(Alarm(minuteOfDay = at(7, 1)))
        clock.change { now -> withNewTimer(60_000, now).withNewTimer(120_000, now) }
        val first = clock.pass(1.minutes).ringingNow.targets
        clock.pass(1.minutes)
        val both = clock.schedule
        val stopped = both.withStopped(first)
        assertEquals(listOf(2), stopped.ringing.map(Ring::alarmId))
        assertEquals(listOf(4), stopped.ringingNow.timers.map(Timer::id))
        val snoozed = both.withSnooze(clock.now, first)
        assertEquals(listOf(2), snoozed.ringing.map(Ring::alarmId))
        assertEquals(2, snoozed.ringingNow.timers.size)
        assertTrue(both.withStopped(both.ringingNow.targets).ringingNow.isQuiet)
        assertTrue(both.withSnooze(clock.now, both.ringingNow.targets).ringing.isEmpty())
    }

    @Test
    fun anEarlierStopCannotDismissAReturningSnooze() {
        val clock = Clockwork("2026-03-10T06:59")
        clock.set(Alarm(minuteOfDay = at(7)))
        val first = clock.pass(1.minutes).ringingNow.targets
        clock.change { now -> withSnooze(now, first) }
        clock.pass(10.minutes)
        clock.change { withStopped(first) }
        assertTrue(clock.isRinging)
    }

    @Test
    fun renamingKeepsTheLiveStateEvenWhenTheDraftIsOlder() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7)))
        val draft = clock.schedule.alarms.single()
        clock.change { now -> withSwitched(1, false, now) }
        clock.set(draft.copy(label = "Train"))
        assertFalse(clock.schedule.alarms.single().isEnabled)
        clock.set(draft.copy(minuteOfDay = at(6, 30)))
        assertEquals("2026-03-10T06:30", clock.nextAlarm())
        clock.pass(30.minutes)
        val active = clock.schedule.alarms.single()
        clock.change { now -> withSnooze(now, ringingNow.targets) }
        clock.set(active.copy(label = "Later"))
        assertEquals("2026-03-10T06:40", clock.nextAlarm())
        clock.set(active.copy(minuteOfDay = at(8)))
        assertEquals("2026-03-10T08:00", clock.nextAlarm())
        assertTrue(clock.schedule.rings.isEmpty())
    }

    @Test
    fun aSkipStaysOnItsOriginalDateOnlyWhileItStillApplies() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.set(Alarm(minuteOfDay = at(7), weekdays = everyDay))
        val draft = clock.schedule.alarms.single()
        clock.change { now -> withSkipped(1, true, now) }
        clock.set(draft.copy(label = "Train"))
        assertEquals("2026-03-11T07:00", clock.nextAlarm())
        clock.set(draft.copy(minuteOfDay = at(6, 30)))
        assertEquals("2026-03-11T06:30", clock.nextAlarm())
        clock.set(draft.copy(weekdays = everyDay - DayOfWeek.TUESDAY))
        assertNull(clock.schedule.alarms.single().skipped)
    }

    @Test
    fun skipUsesTheScheduledSaturdayEvenIfTheClockMovesIntoSunday() {
        val clock = Clockwork("2027-03-27T12:00", "America/Nuuk")
        clock.set(Alarm(minuteOfDay = at(23, 30), weekdays = setOf(DayOfWeek.SATURDAY)))
        assertEquals("2027-03-28T00:30", clock.nextAlarm())
        clock.change { now -> withSkipped(1, true, now) }
        clock.passUntil("2027-03-28T00:30")
        assertFalse(clock.isRinging)
        assertEquals("2027-04-03T23:30", clock.nextAlarm())
    }

    @Test
    fun recoveringLateOnlyUsesTheRemainingWindow() {
        val clock = Clockwork("2026-03-10T06:59")
        clock.set(Alarm(minuteOfDay = at(7)))
        clock.restart(7.minutes)
        assertEquals(clock.now.elapsed + 240_000, clock.schedule.wanted(clock.now).quietAt)
        clock.pass(4.minutes)
        assertFalse(clock.isRinging)
        assertEquals(1, clock.schedule.missed.size)
    }
}
