package me.haroldmartin.risoclock.clock

private val minutes = listOf(
    "ноль", "одна", "две", "три", "четыре", "пять", "шесть", "семь", "восемь", "девять", "десять", "одиннадцать",
    "двенадцать", "тринадцать", "четырнадцать", "пятнадцать", "шестнадцать", "семнадцать", "восемнадцать",
    "девятнадцать",
)
private val tens = listOf("", "", "двадцать", "тридцать", "сорок", "пятьдесят")

// "Of the first" and so on: Russian counts minutes into the hour that has begun.
private val ordinals = listOf(
    "", "первого", "второго", "третьего", "четвёртого", "пятого", "шестого", "седьмого", "восьмого",
    "девятого", "десятого", "одиннадцатого", "двенадцатого",
)
private val before = mapOf(
    35 to "двадцати пяти",
    40 to "двадцати",
    45 to "четверти",
    50 to "десяти",
    55 to "пяти",
)
private const val TEN = 10
private const val TEENS = 10
private const val LAST_TEEN = 19
private const val FEW = 4

/** "Десять минут четвёртого", "половина пятого", "без четверти шесть". */
internal object Russian : Speech {
    override val midnight = "полночь"
    override val noon = "полдень"

    override fun say(hour: Int, minute: Int): String {
        val next = dialHour(hour + 1)
        val coming = before[minute]
        return when {
            minute == 0 -> whole(hour)
            minute == QUARTER -> "четверть ${ordinal(next)}"
            minute == HALF -> "половина ${ordinal(next)}"
            coming != null -> "без $coming ${hourName(next)}"
            else -> "${word(minute)} ${unit(minute)} ${ordinal(next)}"
        }
    }

    private fun ordinal(hour: Int) = ordinals.getOrElse(hour) { "" }

    private fun whole(hour: Int) = when (hour) {
        1 -> hourName(hour)
        in 2..FEW -> "${hourName(hour)} часа"
        else -> "${hourName(hour)} часов"
    }

    // Hours are masculine and minutes feminine, which only one and two show.
    private fun hourName(hour: Int) = when (hour) {
        1 -> "час"
        2 -> "два"
        else -> word(hour)
    }

    private fun word(number: Int): String {
        val unit = number % TEN
        val ten = tens.getOrElse(number / TEN) { "" }
        return when {
            number < minutes.size -> minutes.getOrElse(number) { "" }
            unit == 0 -> ten
            else -> "$ten ${minutes.getOrElse(unit) { "" }}"
        }
    }

    private fun unit(number: Int) = when {
        number in TEENS..LAST_TEEN -> "минут"
        number % TEN == 1 -> "минута"
        number % TEN in 2..FEW -> "минуты"
        else -> "минут"
    }
}
