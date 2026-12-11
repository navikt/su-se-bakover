package no.nav.su.se.bakover.domain.brev.beregning

import dokument.domain.generer.bygger.MånedsfradragForBrev
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.inntekt.domain.grunnlag.Fradrag
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import kotlin.math.roundToInt

// TODO PdfBygger ryddejobb - Må beholdes men kan renames
internal data class BrukerFradragBenyttetIBeregningsperiode(
    private val fradragForBeregningsperiode: List<Fradrag>,
) {
    val fradrag: List<MånedsfradragForBrev> = fradragForBeregningsperiode
        .filter { it.tilhører == FradragTilhører.BRUKER }
        .filter { it.månedsbeløp > 0 }
        .toMånedsfradragPerType()
}

internal data class EpsFradragFraSaksbehandlerIBeregningsperiode(
    private val fradragFraSaksbehandler: List<Fradrag>,
    private val beregningsperiode: Periode,
) {
    val fradrag: List<MånedsfradragForBrev> = fradragFraSaksbehandler
        .filter { it.tilhører == FradragTilhører.EPS }
        .fradragStørreEnn0IPeriode(beregningsperiode)
}

internal fun List<Fradrag>.fradragStørreEnn0IPeriode(periode: Periode) =
    this.filter { it.periode inneholder periode }
        .filter { it.månedsbeløp > 0 }
        .toMånedsfradragPerType()

internal fun List<Fradrag>.toMånedsfradragPerType(): List<MånedsfradragForBrev> =
    this
        .groupBy {
            "${it.fradragstype}${
                it.utenlandskInntekt
                    ?.let { u ->
                        "${u.valuta}${u.beløpIUtenlandskValuta}"
                    }
            }"
        }
        .map { (_, fradrag) ->
            MånedsfradragForBrev(
                type = fradrag[0].fradragstype,
                beløp = fradrag
                    .sumOf { it.månedsbeløp }
                    .roundToInt(),
                utenlandskInntekt = fradrag[0].utenlandskInntekt,
            )
        }
        .sortedBy { it.type.kategori }
