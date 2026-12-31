package me.haroldmartin.risoclock.clock

private const val DIGITS = "零一二三四五六七八九"
private const val TEN = 10

/** "三点一刻", "两点零五分", "四点半". */
internal object Chinese : Speech {
    override val midnight = "午夜十二点"
    override val noon = "中午十二点"

    override fun say(hour: Int, minute: Int): String {
        val oClock = if (hour == 2) "两点" else "${word(hour)}点"
        return when {
            minute == 0 -> "${oClock}整"
            minute == QUARTER -> "${oClock}一刻"
            minute == HALF -> "${oClock}半"
            minute == THREE_QUARTERS -> "${oClock}三刻"
            minute < TEN -> "${oClock}零${word(minute)}分"
            else -> "$oClock${word(minute)}分"
        }
    }

    private fun word(number: Int): String {
        val ten = number / TEN
        val unit = number % TEN
        val head = when (ten) {
            0 -> ""
            1 -> "十"
            else -> "${digit(ten)}十"
        }
        return if (unit == 0 && ten > 0) head else head + digit(unit)
    }

    private fun digit(number: Int) = DIGITS.getOrNull(number)?.toString().orEmpty()
}
