package me.haroldmartin.risoclock.clock

private val numbers = listOf(
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
    "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty", "twenty-one",
    "twenty-two", "twenty-three", "twenty-four", "twenty-five", "twenty-six", "twenty-seven", "twenty-eight",
    "twenty-nine",
)
private const val ROUND = 5

/** "Ten past three", "twenty-three minutes to four", "half past five". */
internal object English : Speech {
    override val midnight = "midnight"
    override val noon = "noon"

    override fun say(hour: Int, minute: Int): String = when {
        minute == 0 -> "${word(hour)} o’clock"
        minute <= HALF -> "${amount(minute)} past ${word(hour)}"
        else -> "${amount(HOUR - minute)} to ${word(dialHour(hour + 1))}"
    }

    private fun word(number: Int) = numbers.getOrElse(number) { number.toString() }

    private fun amount(minutes: Int) = when {
        minutes == QUARTER -> "a quarter"
        minutes == HALF -> "half"
        minutes % ROUND == 0 -> word(minutes)
        minutes == 1 -> "one minute"
        else -> "${word(minutes)} minutes"
    }
}
