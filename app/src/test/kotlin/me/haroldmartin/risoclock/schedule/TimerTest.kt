package me.haroldmartin.risoclock.schedule

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerTest {
    private fun Clockwork.start(minutes: Int) = change { now -> withNewTimer(minutes * 60_000L, now) }

    private fun Clockwork.timer(id: Int = 1) = schedule.timers.single { it.id == id }

    @Test
    fun severalTimersEndOnOneBeat() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.pass(137.milliseconds)
        clock.start(5)
        clock.pass(1_850.milliseconds)
        clock.start(3)
        val ends = clock.schedule.timers.map { (it.state as TimerState.Running).end.elapsed % 1000 }
        assertEquals(listOf(0L, 0L), ends)
        clock.pass(3.minutes)
        assertTrue(clock.timer(2).state is TimerState.Ringing || clock.timer(2).left(clock.now) < 1000)
        assertTrue(clock.timer(1).state is TimerState.Running)
    }

    @Test
    fun pausingKeepsTheExactTimeLeft() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.start(5)
        clock.pass(61.seconds)
        clock.change { now -> withTimerPaused(1, now) }
        assertEquals(TimerState.Paused(239_000), clock.timer().state)
        clock.pass(10.hours)
        clock.change { now -> withTimerStarted(1, now) }
        assertEquals(239_000, clock.timer().left(clock.now))
        clock.change { withTimerReset(1) }
        assertEquals(TimerState.Paused(300_000), clock.timer().state)
    }

    @Test
    fun aTimerIgnoresTheWallClockUntilTheDeviceRestarts() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.start(30)
        clock.setClock("2026-03-10T09:00")
        assertEquals(30 * 60_000L, clock.timer().left(clock.now))
        clock.pass(10.minutes)
        clock.restart(downFor = 5.minutes)
        assertEquals(15 * 60_000L, clock.timer().left(clock.now))
        clock.pass(15.minutes)
        assertTrue(clock.timer().state is TimerState.Ringing)
    }

    @Test
    fun anUnansweredTimerGivesUp() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.start(1)
        clock.pass(1.minutes)
        assertFalse(clock.schedule.ringingNow.isQuiet)
        assertEquals(clock.now.elapsed + 600_000, clock.schedule.wanted(clock.now).quietAt)
        clock.pass(10.minutes)
        assertTrue(clock.schedule.ringingNow.isQuiet)
        assertTrue(clock.schedule.wanted(clock.now).notices.single() is Notice.UnansweredTimer)
        clock.change { withTimerReset(1) }
        assertTrue(clock.schedule.wanted(clock.now).notices.isEmpty())
    }

    @Test
    fun stoppingResetsOnlyWhatRings() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.start(1)
        clock.start(9)
        clock.pass(1.minutes)
        clock.change { withStopped(ringingNow.targets) }
        assertEquals(TimerState.Paused(60_000), clock.timer(1).state)
        assertTrue(clock.timer(2).state is TimerState.Running)
    }

    @Test
    fun aMinuteMoreFromAnyState() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.start(1)
        clock.change { now -> withMinuteAdded(1, now) }
        assertEquals(120_000, clock.timer().left(clock.now))
        clock.pass(2.minutes)
        clock.change { now -> withMinuteAdded(1, now) }
        assertEquals(60_000, clock.timer().left(clock.now))
        clock.change { now -> withTimerPaused(1, now).withMinuteAdded(1, now) }
        assertEquals(TimerState.Paused(120_000), clock.timer().state)
    }

    @Test
    fun recentLengthsComeBackAsQuickTimes() {
        val clock = Clockwork("2026-03-10T06:00")
        assertEquals(listOf(3, 5, 10, 20, 45), clock.schedule.quickLengths.map { it / 60_000 }.map(Long::toInt))
        clock.start(7)
        clock.start(12)
        clock.start(7)
        assertEquals(listOf(7, 12, 3, 5, 10), clock.schedule.quickLengths.map { it / 60_000 }.map(Long::toInt))
    }

    @Test
    fun theStopwatchCountsThroughARestart() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.change { now -> copy(stopwatch = stopwatch.started(now)) }
        clock.pass(90.seconds)
        clock.change { now -> copy(stopwatch = stopwatch.withLap(now)) }
        clock.restart(downFor = 30.seconds)
        assertEquals(120_000, clock.schedule.stopwatch.total(clock.now))
        clock.change { now -> copy(stopwatch = stopwatch.stopped(now)) }
        clock.pass(1.hours)
        assertEquals(120_000, clock.schedule.stopwatch.total(clock.now))
        assertEquals(listOf(90_000L), clock.schedule.stopwatch.lapLengths)
    }

    @Test
    fun anUnsetClockAfterRestartPreservesEarlierDeadlinesAndAllowsNewTimers() {
        val clock = Clockwork("2026-03-10T06:59")
        clock.change { now -> withAlarm(Alarm(minuteOfDay = at(7)), now) }
        clock.pass(1.minutes)
        clock.change { now -> withSnooze(now, ringingNow.targets) }
        clock.start(15)
        val old = clock.schedule
        clock.now = clock.now.copy(boot = 2, elapsed = 0)
        clock.setClock("1970-01-01T01:00")
        assertEquals(old, clock.schedule)
        assertEquals(null, clock.schedule.wanted(clock.now).ringAt)
        clock.start(1)
        clock.pass(1.minutes)
        assertEquals(3, clock.schedule.ringingNow.timers.single().id)
        clock.setClock("2026-03-10T07:05")
        assertEquals("2026-03-10T07:10", clock.nextAlarm())
        assertEquals(600_000L, clock.timer(2).left(clock.now))
        clock.pass(5.minutes)
        assertEquals(1, clock.schedule.ringing.size)
    }

    @Test
    fun aStopwatchReturnsToElapsedTimeAfterBootAndProtectsCompletedLaps() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.change { now -> copy(stopwatch = stopwatch.started(now)) }
        clock.pass(90.seconds)
        clock.change { now -> copy(stopwatch = stopwatch.withLap(now)) }
        clock.restart(30.seconds)
        clock.setClock("2026-03-10T04:00")
        assertEquals(120_000, clock.schedule.stopwatch.total(clock.now))
        clock.change { now -> copy(stopwatch = stopwatch.withLap(now)) }
        assertEquals(listOf(90_000L, 30_000L), clock.schedule.stopwatch.lapLengths)
        clock.restart(downFor = 1.minutes)
        clock.pass(1.seconds)
        assertEquals(181_000, clock.schedule.stopwatch.total(clock.now))
    }

    @Test
    fun anUnsetClockAtTheStartCannotAddDecadesToTheStopwatch() {
        val clock = Clockwork("1970-01-01T01:00")
        clock.change { now -> copy(stopwatch = stopwatch.started(now)) }
        clock.pass(30.seconds)
        clock.change { now -> copy(stopwatch = stopwatch.withLap(now)) }
        clock.pass(10.seconds)
        clock.restart()
        clock.setClock("2026-03-10T06:00")
        clock.pass(1.seconds)
        assertEquals(41_000, clock.schedule.stopwatch.total(clock.now))
        assertEquals(listOf(30_000L), clock.schedule.stopwatch.laps)
    }

    @Test
    fun aTimerWithNoRecoverableDeadlineRemainsVisibleAndCannotRingLate() {
        val clock = Clockwork("1970-01-01T01:00")
        clock.start(5)
        val end = (clock.timer().state as TimerState.Running).end
        clock.restart()
        assertTrue(clock.schedule.available(clock.now).timers.isEmpty())
        clock.setClock("2026-03-10T06:00")
        assertFalse(end.isUsable(clock.now))
        assertEquals(TimerState.Unanswered(end.wall), clock.timer().state)
        assertEquals(null, clock.schedule.wanted(clock.now).ringAt)
        assertTrue(clock.schedule.wanted(clock.now).notices.single() is Notice.UnansweredTimer)
    }

    @Test
    fun losingTheClockBeforeARebootKeepsTheLastValidStopwatchTime() {
        val clock = Clockwork("2026-03-10T06:00")
        clock.change { now -> copy(stopwatch = stopwatch.started(now)) }
        clock.pass(30.seconds)
        clock.setClock("1970-01-01T01:00")
        clock.pass(10.seconds)
        assertEquals(40_000, clock.schedule.stopwatch.total(clock.now))
        clock.restart(downFor = 1.minutes)
        clock.setClock("2026-03-10T06:01:40")
        assertEquals(100_000, clock.schedule.stopwatch.total(clock.now))
    }

    @Test
    fun temporaryClockLossKeepsTheTimerAndSnoozeDeadlinesForTheNextBoot() {
        val clock = Clockwork("2026-03-10T06:59")
        clock.change { now -> withAlarm(Alarm(minuteOfDay = at(7)), now) }
        clock.pass(1.minutes)
        clock.change { now -> withSnooze(now, ringingNow.targets) }
        clock.start(5)
        clock.setClock("1970-01-01T01:00")
        assertEquals(clock.now.wall.plusSeconds(300).toEpochMilli(), clock.schedule.wanted(clock.now).ringAt)
        clock.restart()
        clock.setClock("2026-03-10T07:01")
        assertEquals(240_000L, clock.timer(2).left(clock.now))
        assertEquals("2026-03-10T07:10", clock.nextAlarm())
    }
}
