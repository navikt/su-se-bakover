package dokument.domain.generer.bygger

import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import no.nav.su.se.bakover.common.tid.periode.Periode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BrevDato private constructor(
    private val dato: LocalDate,
) {
    override fun toString(): String = dagOgMåned()

    fun dagOgMåned(): String = dato.format(DateTimeFormatter.ofPattern("d. LLLL yyyy", norwegianLocale))
    fun måned(): String = dato.format(DateTimeFormatter.ofPattern("LLLL yyyy", norwegianLocale))
    fun numerisk(): String = dato.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    companion object {
        private val norwegianLocale: Locale = Locale.of("nb", "NO")

        // Bør lage LocalDate først og bruke toBrevDato
        fun create(dato: LocalDate) = BrevDato(dato)
    }
}

fun LocalDate.toBrevDato() = BrevDato.create(this)

data class BrevPeriode(
    val fraOgMed: BrevDato,
    val tilOgMed: BrevDato,
) {
    override fun toString(): String = numerisk()

    fun dagOgMåned() = "$fraOgMed til $tilOgMed"

    // brukes i tabellceller
    fun numerisk(): String = "${fraOgMed.numerisk()} - ${tilOgMed.numerisk()}"
}

fun Periode.toBrevperiode() = BrevPeriode(
    fraOgMed = fraOgMed.toBrevDato(),
    tilOgMed = tilOgMed.toBrevDato(),
)

fun DatoIntervall.toBrevperiode() = BrevPeriode(
    fraOgMed = fraOgMed.toBrevDato(),
    tilOgMed = tilOgMed.toBrevDato(),
)

data class DokumentTidspunkt(
    private val tidspunkt: LocalDateTime,
) {
    override fun toString(): String = tidspunkt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}
fun LocalDateTime.toDokumentTidspunkt() = DokumentTidspunkt(this)
fun Tidspunkt.toDokumentTidspunkt() = DokumentTidspunkt(this.toLocalDateTime(zoneIdOslo))
