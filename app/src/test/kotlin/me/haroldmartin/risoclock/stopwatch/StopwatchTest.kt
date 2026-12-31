package me.haroldmartin.risoclock.stopwatch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneId
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Stopwatch
import me.haroldmartin.risoclock.schedule.started
import me.haroldmartin.risoclock.schedule.stopped
import me.haroldmartin.risoclock.schedule.withLap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StopwatchTest {
    private val now = Moment(wall = Instant.EPOCH, elapsed = 0, boot = 1, zone = ZoneId.of("UTC"))

    private fun Moment.after(millis: Long) = copy(wall = wall.plusMillis(millis), elapsed = elapsed + millis)

    @Test
    fun hundredthsShowOnlyWhenItStandsStill() {
        assertEquals("5:09", stopwatchText(millis = 309_439, isExact = false))
        assertEquals("5:09.43", stopwatchText(millis = 309_439, isExact = true))
        assertEquals("1:00:00", stopwatchText(millis = 3_600_000, isExact = false))
        assertEquals("0:00.00", stopwatchText(millis = 0, isExact = true))
    }

    @Test
    fun lapsAndPausesAddUp() {
        val run = Stopwatch().started(now).withLap(now.after(61_250)).withLap(now.after(128_770))
            .stopped(now.after(130_000)).started(now.after(500_000)).stopped(now.after(502_000))
        val end = now.after(600_000)
        assertNull(run.nextChange(end))
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        assertEquals(
            "Total: 2:12.00\nLap 1: 1:01.25 (1:01.25)\nLap 2: 1:07.52 (2:08.77)",
            run.report(resources = resources, now = end),
        )
    }

    @Test
    fun itWakesOnceASecond() {
        val run = Stopwatch().started(now)
        assertEquals(1_000L, run.nextChange(now))
        assertEquals(250L, run.nextChange(now.after(4_750)))
        assertEquals(4, run.ticks(now.after(4_750)))
        assertEquals(0, run.ticks(now.after(60_000)))
    }
}
