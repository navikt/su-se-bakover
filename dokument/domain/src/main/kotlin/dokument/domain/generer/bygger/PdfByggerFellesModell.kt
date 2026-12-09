package dokument.domain.generer.bygger

import no.nav.brev.brevbaker.markup.dsl.ContentBuilder
import no.nav.brev.brevbaker.markup.dsl.OutlineBuilder
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.collections.filterNot
import kotlin.collections.isNotEmpty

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

class BeregningsperiodeBrev(
    val ytelsePerMåned: Int,
    val satsbeløpPerMåned: Int,
    val epsFribeløp: Int,
    val fradrag: FradragForBrev,
    val periode: BrevPeriode,
    val sats: String,
)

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

fun List<BeregningsperiodeBrev>.harFradrag(): Boolean {
    return this.any {
        // TODO jah: Rest av Avkorting. Brukes kun fra brev. Det skal egentlig ikke finnes nye avkortingsfradrag i nye behandlinger. Undersøk om vi kan fjerne denne filtreringen.
        it.fradrag.bruker.filterNot { fradrag -> fradrag.type == "Avkorting på grunn av tidligere utenlandsopphold" }
            .isNotEmpty() ||
            it.fradrag.eps.fradrag.isNotEmpty()
    }
}

data class FradragForBrev(
    val bruker: List<MånedsfradragForBrev>,
    val eps: Eps,
) {
    data class Eps(
        val fradrag: List<MånedsfradragForBrev>,
        val harFradragMedSumSomErLavereEnnFribeløp: Boolean,
    )
}

// TODO PdfBygger ryddejobb - type bør være Fradragstype og mapping til tekst bør skje i malene
data class MånedsfradragForBrev(
    val type: String,
    val beløp: Int,
    val utenlandskInntekt: UtenlandskInntekt?,
)

data class SatsoversiktBrev(
    val perioder: List<Satsperiode>,
) {
    data class Satsperiode(
        val fraOgMed: String,
        val tilOgMed: String,
        val sats: String,
        val satsBeløp: Int,
        val satsGrunn: String,
    )
}
