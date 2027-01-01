package me.haroldmartin.risoclock.timer

import java.time.Instant
import java.time.ZoneId
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Timer
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.schedule.left
import me.haroldmartin.risoclock.schedule.stamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SECOND = 1_000L
private const val MINUTE = 60 * SECOND

class TimerFaceTest {
    private val now = Moment(wall = Instant.EPOCH, elapsed = 0, boot = 1, zone = ZoneId.of("UTC"))

    private fun running(length: Long, left: Long = length) =
        Timer(id = 1, length = length, state = TimerState.Running(now.stamp(millisFromNow = left)))

    private fun Moment.after(millis: Long) = copy(wall = wall.plusMillis(millis), elapsed = elapsed + millis)

    @Test
    fun minutesFirstAndSecondsInTheLastOne() {
        assertEquals(TimeLeft.Minutes(5), running(5 * MINUTE).timeLeft(now))
        assertEquals(TimeLeft.Minutes(5), running(length = 5 * MINUTE, left = 4 * MINUTE + 1).timeLeft(now))
        assertEquals(TimeLeft.Minutes(2), running(length = 5 * MINUTE, left = MINUTE + 1).timeLeft(now))
        assertEquals(TimeLeft.Seconds(60), running(length = 5 * MINUTE, left = MINUTE).timeLeft(now))
        assertEquals(TimeLeft.Seconds(1), running(length = 5 * MINUTE, left = 1).timeLeft(now))
    }

    @Test
    fun theRingRefillsOnceWhenItSwitchesToSeconds() {
        val timer = running(7 * MINUTE)
        val before = (0 until 6 * MINUTE step 500).map { timer.ticks(now.after(it)) }
        assertEquals(60, before.first())
        assertEquals(before.sortedDescending(), before)
        assertEquals(18, before.last())
        assertEquals(MINUTE, listOf(running(5 * MINUTE)).nextChange(now))
        assertEquals(60, timer.ticks(now.after(6 * MINUTE)))
        assertEquals(59, timer.ticks(now.after(6 * MINUTE + SECOND)))
        assertEquals(30, running(30 * SECOND).ticks(now))
        assertEquals(1, timer.ticks(now.after(7 * MINUTE - 1)))
        assertEquals(0, timer.ticks(now.after(7 * MINUTE)))
    }

    // Walks through a timer as the page does and checks that no change of its looks is missed.
    @Test
    fun theBeatCatchesEveryChange() {
        val timer = running(3 * MINUTE + 700)
        val beats = generateSequence(now) { at -> listOf(timer).nextChange(at)?.let { wait -> at.after(wait) } }.toList()
        assertTrue(beats.size < 130)
        beats.zip(beats.drop(1)).forEach { (from, to) ->
            val justBefore = to.after(-1)
            assertEquals(timer.timeLeft(from), timer.timeLeft(justBefore))
            assertEquals(timer.ticks(from), timer.ticks(justBefore))
        }
        assertEquals(0, beats.last().let(timer::left))
        assertNull(listOf(timer).nextChange(beats.last()))
    }

    @Test
    fun aPausedTimerShowsExactTime() {
        assertEquals("1:05:09", clockText(65 * MINUTE + 9 * SECOND))
        assertEquals("5:09", clockText(5 * MINUTE + 9 * SECOND))
        assertEquals("0:09", clockText(8 * SECOND + 1))
        assertEquals("0:00", clockText(0))
    }

    @Test
    fun digitsFillFromTheRight() {
        assertEquals("130", "".typed("1").typed("3").typed("0"))
        assertEquals(90 * SECOND, "130".toLength())
        assertEquals(90 * SECOND, "90".toLength())
        assertEquals("", "".typed("00"))
        assertEquals("123456", "123456".typed("7"))
        assertEquals((12 * 60 + 34) * MINUTE + 56 * SECOND, "123456".toLength())
    }
}
