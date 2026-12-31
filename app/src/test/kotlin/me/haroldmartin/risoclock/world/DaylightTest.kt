package me.haroldmartin.risoclock.world

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaylightTest {
    private data class Case(val place: Place, val zone: String, val day: String, val rise: String, val set: String)

    // The expected times come from the equations of NOAA's solar calculator, which the app doesn't use.
    private fun check(case: Case) {
        val zone = ZoneId.of(case.zone)
        val start = LocalDate.parse(case.day).atStartOfDay(zone).toInstant()
        val nights = case.place.nights(start, start + Duration.ofDays(1))
        val rise = nights.mapNotNull(Night::sunrise).single().atZone(zone).toLocalTime()
        val set = nights.mapNotNull(Night::sunset).single().atZone(zone).toLocalTime()
        fun gap(first: LocalTime, second: String) = Duration.between(first, LocalTime.parse(second)).abs().toMinutes()
        assertTrue("$case: sunrise $rise", gap(rise, case.rise) <= 2)
        assertTrue("$case: sunset $set", gap(set, case.set) <= 2)
    }

    @Test
    fun knownDays() {
        listOf(
            Case(Place(51.5074, -0.1278), "Europe/London", "2026-06-21", "04:43", "21:21"),
            Case(Place(51.5074, -0.1278), "Europe/London", "2026-12-21", "08:03", "15:53"),
            Case(Place(40.7128, -74.0060), "America/New_York", "2026-03-20", "06:59", "19:08"),
            Case(Place(-33.8688, 151.2093), "Australia/Sydney", "2026-12-21", "05:40", "20:05"),
            Case(Place(35.6762, 139.6503), "Asia/Tokyo", "2026-09-23", "05:29", "17:37"),
            Case(Place(0.0, 0.0), "UTC", "2026-03-20", "06:04", "18:10"),
            Case(Place(64.1466, -21.9426), "Atlantic/Reykjavik", "2026-12-21", "11:22", "15:29"),
            Case(Place(64.1466, -21.9426), "Atlantic/Reykjavik", "2026-05-10", "04:29", "22:21"),
            Case(Place(-54.8019, -68.3030), "America/Argentina/Ushuaia", "2026-06-21", "09:58", "17:11"),
            Case(Place(-0.1807, -78.4678), "America/Guayaquil", "2026-11-02", "05:53", "18:01"),
            Case(Place(28.6139, 77.2090), "Asia/Kolkata", "2026-02-14", "07:00", "18:10"),
            Case(Place(21.3069, -157.8583), "Pacific/Honolulu", "2026-07-04", "05:54", "19:17"),
        ).forEach(::check)
    }

    @Test
    fun polarDayAndNight() {
        val tromso = Place(69.6492, 18.9553)
        val summer = LocalDate.parse("2026-06-21").atStartOfDay(ZoneId.of("Europe/Oslo")).toInstant()
        assertTrue(tromso.nights(summer, summer + Duration.ofDays(1)).isEmpty())
        val winter = LocalDate.parse("2026-12-21").atStartOfDay(ZoneId.of("Europe/Oslo")).toInstant()
        val night = tromso.nights(winter, winter + Duration.ofDays(1)).single()
        assertEquals(Night(winter, winter + Duration.ofDays(1), null, null), night)
    }
}
