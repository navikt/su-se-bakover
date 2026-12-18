package dokument.domain.generer.bygger

import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val localNo = Locale.of("nb", "NO")
private val ddMMyyy = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val dagOgMånedFormat = DateTimeFormatter.ofPattern("d. LLLL yyyy", localNo)
private val datoOgTidspunktFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

/** Hovedsaklig skal denne brukes i brevtekst. Eksempel: 1. mai 2020 */
fun LocalDate.dagOgMåned(): String = format(dagOgMånedFormat)

/** Hovedsakelig skal denne brukes i tabeller. Eksempel: 01.05.2020 */
fun LocalDate.dato(): String = format(ddMMyyy)

/** Eksempel: 1. mai 2020 til 31. mai 2020. Gjelder også [no.nav.su.se.bakover.common.tid.periode.Periode]. */
fun DatoIntervall.fraOgMedTilOgMed(): String = "fra ${fraOgMed.dagOgMåned()} til og med ${tilOgMed.dagOgMåned()}"

/** Denne skal brukes i tabellceller. Eksempel: 01.05.2020 - 31.05.2020. */
fun DatoIntervall.fraOgTilDato(): String = "${fraOgMed.dato()} - ${tilOgMed.dato()}"

/** Eksempel: 01.05.2020 13:45 */
fun LocalDateTime.datoOgTidspunkt(): String = format(datoOgTidspunktFormat)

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
