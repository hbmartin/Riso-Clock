package me.haroldmartin.risoclock.clock

import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWordsTest {
    private fun say(language: String, vararg times: String) =
        times.map { LocalTime.parse(it).inWords(Locale.forLanguageTag(language)) }

    @Test
    fun peopleSayItLikeThis() {
        assertEquals(
            listOf("Three o’clock", "A quarter past three", "Twenty-three minutes to four", "Half past twelve", "Midnight"),
            say("en", "15:00", "03:15", "03:37", "12:30", "00:00"),
        )
        assertEquals(
            listOf("Ein Uhr", "Fünf vor halb vier", "Halb eins", "Viertel vor eins", "Drei Uhr einundzwanzig"),
            say("de", "13:00", "15:25", "12:30", "00:45", "03:21"),
        )
        assertEquals(
            listOf("La una y media", "Las cuatro menos cuarto", "Las doce y cinco", "La una menos diez", "Mediodía"),
            say("es", "13:30", "15:45", "00:05", "12:50", "12:00"),
        )
        assertEquals(
            listOf("Une heure", "Trois heures et quart", "Quatre heures moins vingt", "Trois heures vingt et une"),
            say("fr", "01:00", "15:15", "15:40", "03:21"),
        )
        assertEquals(
            listOf("Час", "Два часа", "Пять часов", "Десять минут четвёртого", "Без пяти час", "Половина первого"),
            say("ru", "13:00", "14:00", "17:00", "15:10", "12:55", "12:30"),
        )
        assertEquals(
            listOf("两点整", "三点零五分", "三点一刻", "十一点半", "三点五十八分"),
            say("zh-CN", "14:00", "15:05", "15:15", "23:30", "15:58"),
        )
        assertEquals(listOf("Three o’clock"), say("pt", "15:00"))
    }

    @Test
    fun everyMinuteHasItsOwnWords() {
        listOf("en", "de", "es", "fr", "ru", "zh-CN").forEach { language ->
            val locale = Locale.forLanguageTag(language)
            val spoken = (0 until 24 * 60).map { LocalTime.of(it / 60, it % 60).inWords(locale) }
            assertTrue(language, spoken.all { text -> text.isNotBlank() && text.none(Char::isDigit) && "  " !in text })
            // Morning and afternoon share their words, except midnight and noon.
            assertEquals(language, 721, spoken.distinct().size)
        }
    }
}
