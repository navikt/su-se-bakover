package dokument.domain.generer.bygger

import no.nav.brev.brevbaker.markup.dsl.ContentBuilder
import no.nav.brev.brevbaker.markup.dsl.OutlineBuilder
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.tid.periode.Periode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

typealias Innhold = OutlineBuilder<ContentBuilder>

data class BrevDato private constructor(
    val dato: LocalDate,
) {
    override fun toString(): String {
        return dato.format(ddMMyyyyFormatter)
    }

    fun dagOgMåned(): String = dato.format(dagOgMånedFormat)
    fun måned(): String = dato.format(månedFormat)

    companion object {
        private val norwegianLocale: Locale = Locale.of("nb", "NO")
        private val ddMMyyyyFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        private val dagOgMånedFormat = DateTimeFormatter.ofPattern("d. LLLL yyyy", norwegianLocale)
        private val månedFormat = DateTimeFormatter.ofPattern("LLLL yyyy", norwegianLocale)

        fun create(dato: LocalDate) = BrevDato(dato)
    }
}

fun LocalDate.toBrevDato() = BrevDato.create(this)

data class BrevPeriode(
    val fraOgMed: String,
    val tilOgMed: String,
)

fun Periode.tilBrevperiode(): BrevPeriode {
    return BrevPeriode(
        fraOgMed = fraOgMed.ddMMyyyy(),
        tilOgMed = tilOgMed.ddMMyyyy(),
    )
}
