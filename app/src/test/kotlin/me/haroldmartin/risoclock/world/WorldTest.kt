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
    fun homeShowsOnlyInAnotherZone() {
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
            val hour = day.hoursIn(delhi).nearestHour(day.timeAt(step / 199f))
            assertEquals(0, hour.atZone(delhi).minute)
            assertEquals(hour, hour.coerceIn(day.start, day.end))
        }
        assertEquals(day.start, day.hoursIn(morning.zone).nearestHour(day.start.minusSeconds(7200)))
        assertEquals(day.end, day.hoursIn(morning.zone).nearestHour(day.end.plusSeconds(3600)))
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

    @Test
    fun aSeasonalMatchDoesNotChangeHomeOrHere() {
        val zone = "America/Los_Angeles"
        val data = Settings(home = "C83", hereByZone = mapOf(zone to "C83"))
        val summer = data.on(at("2026-07-01T12:00", zone))
        assertEquals(listOf(Standing.Here, Standing.Home), summer.standings)
        assertEquals(zone, summer.rows.first().city.zoneId)
        assertEquals(0, summer.rows.last().ahead)
        assertEquals(1, data.on(at("2026-12-01T12:00", zone)).rows.last().ahead / 60)
        assertEquals(listOf(Standing.Here), Settings(home = NEW_YORK).on(at("2026-07-01T12:00", "US/Eastern")).standings)
    }

    @Test
    fun everyDrawnHourCanBeSelectedIncludingBothRepeatedHours() {
        val paris = morning.zone
        val delhi = ZoneId.of("Asia/Kolkata")
        for (date in listOf("2026-03-29", "2026-10-25")) {
            val day = Settings().on(at("${date}T12:00:00")).day
            val local = day.hoursIn(paris)
            assertEquals(if (date.endsWith("29")) 24 else 26, local.size)
            assertEquals(day.end, local.last())
            assertEquals(day.start.plusSeconds(1800), day.hoursIn(delhi).first())
            for (zone in listOf(paris, delhi)) {
                val marks = day.hoursIn(zone)
                marks.forEach { hour ->
                    assertEquals(0, hour.atZone(zone).minute)
                    assertEquals(hour, marks.nearestHour(day.timeAt(day.shareOf(hour))))
                }
            }
        }
    }

    @Test
    fun aRollbackAcrossEitherDayBoundaryKeepsEveryHour() {
        val city = ZoneId.of("Antarctica/Troll")
        val midnight = Instant.parse("2026-10-25T00:00:00Z")
        for (start in listOf(midnight, midnight.minusSeconds(23 * 3600L))) {
            val hours = (0L..24L).map { start.plusSeconds(it * 3600) }
            val day = StripDay(start, hours.last())
            assertEquals(hours, day.hoursIn(city))
        }
    }
}
