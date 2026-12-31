package me.haroldmartin.risoclock.clock

import java.time.LocalTime
import java.util.Locale

internal const val QUARTER = 15
internal const val HALF = 30
internal const val THREE_QUARTERS = 45
internal const val HOUR = 60
private const val NOON = 12

/** Says a time the way people do in one language. [hour] is 1 to 12. Midnight and noon come as whole phrases. */
internal interface Speech {
    val midnight: String
    val noon: String

    fun say(hour: Int, minute: Int): String
}

private val speeches = mapOf(
    "de" to German,
    "es" to Spanish,
    "fr" to French,
    "ru" to Russian,
    "zh" to Chinese,
)

/** Twelve for noon and midnight, as on a dial. */
internal fun dialHour(hour: Int): Int = (hour + NOON - 1) % NOON + 1

/** The time in words in [locale]'s language, or in English when that language isn't supported. */
internal fun LocalTime.inWords(locale: Locale): String {
    val speech = speeches[locale.language] ?: English
    val words = when {
        minute == 0 && hour == 0 -> speech.midnight
        minute == 0 && hour == NOON -> speech.noon
        else -> speech.say(hour = dialHour(hour), minute = minute)
    }
    return words.replaceFirstChar { it.titlecase(locale) }
}
