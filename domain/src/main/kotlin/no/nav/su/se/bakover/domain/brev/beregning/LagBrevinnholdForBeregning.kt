package no.nav.su.se.bakover.domain.brev.beregning

import beregning.domain.EkvivalenteMånedsberegninger
import beregning.domain.SlåSammenEkvivalenteMånedsberegningerTilBeregningsperioder
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.inntekt.domain.grunnlag.Fradrag
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import kotlin.collections.component1
import kotlin.collections.component2
import kotlin.collections.isNotEmpty
import kotlin.math.roundToInt
import beregning.domain.Beregning as FaktiskBeregning

/** Beregningsperiodene slik de vises i brev. Måneder med lik beregning slås sammen til én periode. */
internal fun FaktiskBeregning.tilBeregningsperioderForBrev(): List<BeregningsperiodeBrev> =
    SlåSammenEkvivalenteMånedsberegningerTilBeregningsperioder(getMånedsberegninger()).beregningsperioder.map { beregningsperiode ->
        BeregningsperiodeBrev(
            periode = beregningsperiode.periode,
            ytelsePerMåned = beregningsperiode.getSumYtelse(),
            satsbeløpPerMåned = beregningsperiode.getSatsbeløp().roundToInt(),
            epsFribeløp = beregningsperiode.getFribeløpForEps().roundToInt(),
            fradrag = FradragForBrev(
                bruker = beregningsperiode.fradrag().brukerFradragForBrev(),
                eps = finnFradragForEps(beregningsperiode),
            ),
            sats = beregningsperiode.getSats().toString().lowercase(),
        )
    }

/**
 * Å finne fradragene for EPS er litt mer komplisert, fordi beregningen ikke tar vare på fradragstypene.
 * Når hver måned beregnes, slås alle fradrag for EPS sammen til ett fradrag av typen
 * [vilkår.inntekt.domain.grunnlag.Fradragstype.BeregnetFradragEPS], hvis summen av fradragene er høyere enn
 * fribeløpet for måneden. Ellers brukes ingen av fradragene i beregningen.
 * For å finne typene til fradragene som faktisk ble brukt, må vi gå tilbake til fradragene saksbehandler la inn.
 */
private fun FaktiskBeregning.finnFradragForEps(beregningsperiode: EkvivalenteMånedsberegninger): FradragForBrev.Eps {
    // finn alle fradrag saksbehandler la inn som gjelder for perioden
    val epsFradragFraSaksbehandler = getFradrag().epsFradragForBrev(beregningsperiode.periode)

    return when (beregningsperiode.erFradragForEpsBenyttetIBeregning()) {
        true -> FradragForBrev.Eps(
            fradrag = epsFradragFraSaksbehandler,
            // fradragene for EPS er brukt i beregningen, så summen kan ikke være under fribeløpet
            harFradragMedSumSomErLavereEnnFribeløp = false,
        )
        false -> FradragForBrev.Eps(
            // ingen fradrag for EPS er brukt i beregningen, så ingen fradrag for EPS vises
            fradrag = emptyList(),
            // det finnes fradrag for EPS, men de er ikke tatt med i beregningen
            harFradragMedSumSomErLavereEnnFribeløp = epsFradragFraSaksbehandler.isNotEmpty(),
        )
    }
}

/** Fradrag som tilhører bruker og er større enn 0, slått sammen per type. */
internal fun List<Fradrag>.brukerFradragForBrev(): List<MånedsfradragForBrev> =
    this.filter { it.tilhører == FradragTilhører.BRUKER }
        .filter { it.månedsbeløp > 0 }
        .toMånedsfradragPerType()

/**
 * Fradrag saksbehandler la inn for EPS som gjelder for [beregningsperiode] og er større enn 0,
 * slått sammen per type.
 */
internal fun List<Fradrag>.epsFradragForBrev(beregningsperiode: Periode): List<MånedsfradragForBrev> =
    this.filter { it.tilhører == FradragTilhører.EPS }
        .fradragStørreEnn0IPeriode(beregningsperiode)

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
