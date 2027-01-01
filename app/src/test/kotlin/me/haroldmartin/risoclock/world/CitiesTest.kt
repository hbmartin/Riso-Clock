package me.haroldmartin.risoclock.world

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CitiesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun cities(language: String): Cities {
        val setup = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
        return context.createConfigurationContext(setup).resources.readCities()
    }

    @Test
    fun everyLanguageNamesEveryCity() {
        listOf("en", "de", "es", "fr", "ru", "zh-CN").forEach { language ->
            val all = cities(language).all
            assertEquals(language, 340, all.size)
            assertEquals(language, 340, all.map(City::id).distinct().size)
            assertTrue(language, all.all { it.name.isNotBlank() })
        }
        assertEquals("Москва", cities("ru").all.single { it.zoneId == "Europe/Moscow" && it.name.startsWith("М") }.name)
    }

    @Test
    fun everyCityLiesWhereItsClockSaysItDoes() {
        val noon = LocalDate.parse("2026-01-15").atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC)
        cities("en").all.forEach { city ->
            val place = city.place
            assertNotNull(city.name, place)
            assertTrue(city.name, place!!.latitude in -90.0..90.0 && place.longitude in -180.0..180.0)
            val solar = place.longitude / 15
            val clock = city.zone.rules.getOffset(noon).totalSeconds / 3600.0
            val gap = abs(solar - clock).let { minOf(it, 24 - it) }
            // The South Pole keeps New Zealand's time.
            assertTrue("${city.name} $solar $clock", gap <= 3.6 || place.latitude == -90.0)
        }
    }

    @Test
    fun aZoneFindsItsMainCity() {
        val cities = cities("en")
        fun name(zone: String) = cities.mainOf(ZoneId.of(zone)).name
        assertEquals("New York", name("America/New_York"))
        assertEquals("Berlin", name("Europe/Berlin"))
        assertEquals("Los Angeles", name("America/Los_Angeles"))
        assertEquals("London", name("Europe/London"))
        assertEquals("Toronto", name("America/Toronto"))
        assertEquals("Sydney", name("Australia/Sydney"))
        assertEquals("Jerusalem", name("Asia/Jerusalem"))
        assertEquals("Kiev", name("Europe/Kyiv"))
        // Zones that only have an older or newer name in the list, or none.
        assertEquals("Kolkata", name("Asia/Kolkata"))
        assertEquals("Kolkata", name("Asia/Calcutta"))
        assertEquals("Ushuaia", name("America/Argentina/Ushuaia"))
        assertNotNull(cities.mainOf(ZoneId.of("America/Argentina/Ushuaia")).place)
        assertEquals("Berlin", cities.resolve("Europe/Berlin")?.name)
        assertEquals(cities.all.first(), cities.resolve("C1"))
        assertEquals(null, cities.resolve("nonsense"))
    }

    @Test
    fun hereOffersTheZoneItselfWhenItHasNoListedCity() {
        val cities = cities("en")
        for (id in listOf("UTC", "GMT")) {
            val zone = ZoneId.of(id)
            val choice = cities.choicesForHere(zone).single()
            assertEquals(zone, choice.zone)
            assertEquals(choice, cities.resolve(choice.id))
        }
    }
}
