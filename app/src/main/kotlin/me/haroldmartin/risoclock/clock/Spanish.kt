package me.haroldmartin.risoclock.clock

private val numbers = listOf(
    "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce",
    "trece", "catorce", "cuarto", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiuno",
    "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis", "veintisiete", "veintiocho",
    "veintinueve", "media",
)

/** "Las tres y cuarto", "las cuatro menos diez", "la una y media". */
internal object Spanish : Speech {
    override val midnight = "medianoche"
    override val noon = "mediodía"

    override fun say(hour: Int, minute: Int): String = when {
        minute == 0 -> "${article(hour)} en punto"
        minute <= HALF -> "${article(hour)} y ${word(minute)}"
        else -> "${article(dialHour(hour + 1))} menos ${word(HOUR - minute)}"
    }

    private fun article(hour: Int) = if (hour == 1) "la una" else "las ${word(hour)}"

    private fun word(number: Int) = numbers.getOrElse(number) { number.toString() }
}
