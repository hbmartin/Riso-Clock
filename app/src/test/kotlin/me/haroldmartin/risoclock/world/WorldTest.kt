package me.haroldmartin.risoclock.world

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import me.haroldmartin.risoclock.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val NEW_YORK = "C78"
private const val TOKYO = "C139"
private const val DELHI = "C258"

@RunWith(AndroidJUnit4::class)
class WorldTest {
    private val places = ApplicationProvider.getApplicationContext<Context>().resources.readCities()
    private val morning = at("2026-03-24T10:09:00")

    private fun at(local: String, zone: String = "Europe/Paris") =
        ZonedDateTime.of(java.time.LocalDateTime.parse(local), ZoneId.of(zone))

    private fun Settings.on(now: ZonedDateTime, shown: Instant? = null) = world(cities = places, now = now, shown = shown)

    private val World.standings get() = rows.map { it.standing }

    @Test
    fun homeShowsOnlyWhileTheClockDiffers() {
        val settings = Settings(home = NEW_YORK, cities = listOf(TOKYO, DELHI))
        assertEquals(listOf(Standing.Here, Standing.Home, Standing.Other, Standing.Other), settings.on(morning).standings)
        val back = settings.on(at("2026-03-24T10:09:00", zone = "America/New_York"))
        assertEquals(listOf(Standing.Here, Standing.Other, Standing.Other), back.standings)
    }

    @Test
    fun differencesCountFromHere() {
        val rows = Settings(home = NEW_YORK, cities = listOf(TOKYO, DELHI)).on(morning).rows
        assertEquals(listOf(0, -5 * 60, 8 * 60, 4 * 60 + 30), rows.map { it.ahead })
        val evening = Settings(cities = listOf(TOKYO)).on(at("2026-03-24T20:00:00")).rows
        assertEquals(listOf(0, 1), evening.map { it.dayOffset })
    }

    @Test
    fun aClockChangeIsAnnouncedAWeekAhead() {
        val change = Settings().on(morning).rows.map { it.change }.firstOrNull()
        assertEquals("2026-03-29T01:00:00Z", change?.instant.toString())
        assertNull(Settings().on(at("2026-03-20T10:00:00")).rows.map { it.change }.firstOrNull())
        assertNotNull(Settings().on(at("2026-03-22T10:00:00")).rows.map { it.change }.firstOrNull())
    }

    @Test
    fun anotherMomentMovesEveryCityUntilTheDayIsOver() {
        val settings = Settings(cities = listOf(TOKYO))
        val shown = at("2026-03-24T15:00:00").toInstant()
        assertEquals(listOf(15, 23), settings.on(now = morning, shown = shown).rows.map { it.local.hour })
        val nextDay = settings.on(now = at("2026-03-25T08:00:00"), shown = shown)
        assertEquals(listOf(8, 16), nextDay.rows.map { it.local.hour })
    }

    @Test
    fun aTapPicksAWholeHourOnThatCitysClockWithinTheDay() {
        val day = Settings().on(morning).day
        val delhi = ZoneId.of("Asia/Kolkata")
        repeat(200) { step ->
            val hour = day.nearestHour(time = day.timeAt(step / 199f), city = delhi)
            assertEquals(0, hour.atZone(delhi).minute)
            assertEquals(hour, hour.coerceIn(day.start, day.end))
        }
        assertEquals(day.start, day.nearestHour(time = day.start.minusSeconds(7200), city = morning.zone))
        assertEquals(day.end, day.nearestHour(time = day.end.plusSeconds(3600), city = morning.zone))
    }

    @Test
    fun aShortDayStillFillsTheStrip() {
        val day = Settings().on(at("2026-03-29T12:00:00")).day
        assertEquals(23 * 3600L, day.end.epochSecond - day.start.epochSecond)
        assertEquals(11 / 23f, day.shareOf(at("2026-03-29T12:00:00").toInstant()), 1e-4f)
    }

    @Test
    fun citiesMoveOneStepAndStopAtTheEdge() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), list.moved(id = "b", by = -1))
        assertEquals(listOf("a", "c", "b"), list.moved(id = "b", by = 1))
        assertEquals(list, list.moved(id = "a", by = -1))
        assertEquals(list, list.moved(id = "c", by = 1))
        assertEquals(list, list.moved(id = "x", by = 1))
        assertEquals(emptyList<String>(), emptyList<String>().moved(id = "x", by = 1))
    }
}
