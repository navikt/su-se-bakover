package dokument.domain.generer.bygger

import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val norwegianLocale: Locale = Locale.of("nb", "NO")
private val dagOgMånedFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d. LLLL yyyy", norwegianLocale)
private val månedFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", norwegianLocale)
private val numeriskFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val datoOgTidspunktFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

/** Eksempel: 1. mai 2020 */
fun LocalDate.dagOgMåned(): String = format(dagOgMånedFormat)

/** Eksempel: mai 2020 */
fun LocalDate.måned(): String = format(månedFormat)

/** Eksempel: 01.05.2020 */
fun LocalDate.numerisk(): String = format(numeriskFormat)

/** Eksempel: 1. mai 2020 til 31. mai 2020. Gjelder også [no.nav.su.se.bakover.common.tid.periode.Periode]. */
fun DatoIntervall.dagOgMåned(): String = "${fraOgMed.dagOgMåned()} til ${tilOgMed.dagOgMåned()}"

/** Eksempel: 01.05.2020 - 31.05.2020. Brukes i tabellceller. */
fun DatoIntervall.numerisk(): String = "${fraOgMed.numerisk()} - ${tilOgMed.numerisk()}"

/** Eksempel: 01.05.2020 13:45 */
fun LocalDateTime.datoOgTidspunkt(): String = format(datoOgTidspunktFormat)
