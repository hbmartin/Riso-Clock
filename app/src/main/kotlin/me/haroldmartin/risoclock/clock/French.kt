package me.haroldmartin.risoclock.clock

private val small = listOf(
    "zéro", "une", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze",
    "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf",
)
private val tens = listOf("", "", "vingt", "trente", "quarante", "cinquante")
private val before = mapOf(
    35 to "vingt-cinq",
    40 to "vingt",
    45 to "le quart",
    50 to "dix",
    55 to "cinq",
)
private const val TEN = 10

/** "Trois heures et quart", "quatre heures moins dix", "trois heures trente-sept". */
internal object French : Speech {
    override val midnight = "minuit"
    override val noon = "midi"

    override fun say(hour: Int, minute: Int): String {
        val coming = before[minute]
        return when {
            minute == 0 -> hours(hour)
            minute == QUARTER -> "${hours(hour)} et quart"
            minute == HALF -> "${hours(hour)} et demie"
            coming != null -> "${hours(dialHour(hour + 1))} moins $coming"
            else -> "${hours(hour)} ${word(minute)}"
        }
    }

    private fun hours(hour: Int) = if (hour == 1) "une heure" else "${word(hour)} heures"

    // Minutes and hours are feminine, so one is "une" everywhere.
    private fun word(number: Int): String {
        val unit = number % TEN
        val ten = tens.getOrElse(number / TEN) { "" }
        return when {
            number < small.size -> small.getOrElse(number) { "" }
            unit == 0 -> ten
            unit == 1 -> "$ten et une"
            else -> "$ten-${small.getOrElse(unit) { "" }}"
        }
    }
}
