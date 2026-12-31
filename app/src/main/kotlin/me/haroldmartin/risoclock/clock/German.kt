package me.haroldmartin.risoclock.clock

private val small = listOf(
    "null", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn", "elf", "zwölf",
    "dreizehn", "vierzehn", "fünfzehn", "sechzehn", "siebzehn", "achtzehn", "neunzehn",
)
private val tens = listOf("", "", "zwanzig", "dreißig", "vierzig", "fünfzig")

// What people say around the half hour. The rest is read out as "drei Uhr siebzehn".
private val before = mapOf(
    5 to "fünf nach",
    10 to "zehn nach",
    15 to "Viertel nach",
    20 to "zwanzig nach",
)
private val after = mapOf(
    25 to "fünf vor halb",
    30 to "halb",
    35 to "fünf nach halb",
    40 to "zwanzig vor",
    45 to "Viertel vor",
    50 to "zehn vor",
    55 to "fünf vor",
)
private const val TEN = 10

internal object German : Speech {
    override val midnight = "Mitternacht"
    override val noon = "zwölf Uhr mittags"

    override fun say(hour: Int, minute: Int): String {
        val past = before[minute]
        val coming = after[minute]
        val oClock = if (hour == 1) "ein Uhr" else "${word(hour)} Uhr"
        return when {
            minute == 0 -> oClock
            past != null -> "$past ${word(hour)}"
            coming != null -> "$coming ${word(dialHour(hour + 1))}"
            else -> "$oClock ${word(minute)}"
        }
    }

    private fun word(number: Int): String {
        val unit = number % TEN
        val ten = tens.getOrElse(number / TEN) { "" }
        return when {
            number < small.size -> small.getOrElse(number) { "" }
            unit == 0 -> ten
            unit == 1 -> "einund$ten"
            else -> "${small.getOrElse(unit) { "" }}und$ten"
        }
    }
}
