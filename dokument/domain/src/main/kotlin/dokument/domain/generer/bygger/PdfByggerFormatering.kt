package dokument.domain.generer.bygger

import java.time.format.DateTimeFormatter

// TODO PdfBygger ryddejobb - ta i bruk disse når LocalDate formateres i malene
private val norskDato: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val årMåned: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

fun Int.kroner(utenDesimaler: Boolean = false): String = kroner(toString(), utenDesimaler)

fun Double.kroner(utenDesimaler: Boolean = false): String = kroner(toBigDecimal().toPlainString(), utenDesimaler)

private fun kroner(streng: String, utenDesimaler: Boolean): String {
    val deler = streng.split(".")
    val heltall = deler.first().reversed().chunked(3).joinToString("\u00A0").reversed()
    if (utenDesimaler) return heltall
    val desimaler = deler.drop(1).firstOrNull()?.let { (it + "0").substring(0, 2) } ?: "00"
    return "$heltall,$desimaler"
}

fun String.storForbokstav(): String =
    lowercase().replaceFirstChar { it.uppercase() }

fun avslagsparagrafer(paragrafer: List<Int>): String {
    if (paragrafer.isEmpty()) return ""

    val tekster = paragrafer.map { paragraf -> paragraf.toString() }
    val prefiks = if (paragrafer.size > 1) "§§" else "§"
    return "$prefiks ${tekster.somOppramsing()}"
}

private fun List<String>.somOppramsing(): String = when (size) {
    0 -> ""
    1 -> first()
    else -> dropLast(1).joinToString(", ") + " og " + last()
}
