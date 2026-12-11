package no.nav.su.se.bakover.domain.brev.beregning

import beregning.domain.EkvivalenteMånedsberegninger
import beregning.domain.SlåSammenEkvivalenteMånedsberegningerTilBeregningsperioder
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import kotlin.collections.isNotEmpty
import kotlin.math.roundToInt
import beregning.domain.Beregning as FaktiskBeregning

// TODO PdfBygger ryddejobb - Må beholdes men kan renames
data class LagBrevinnholdForBeregning(
    private val beregning: FaktiskBeregning,
) {
    internal val brevInnhold: List<BeregningsperiodeBrev> =
        SlåSammenEkvivalenteMånedsberegningerTilBeregningsperioder(beregning.getMånedsberegninger()).beregningsperioder.map { beregningsperiode ->
            BeregningsperiodeBrev(
                periode = beregningsperiode.periode,
                ytelsePerMåned = beregningsperiode.getSumYtelse(),
                satsbeløpPerMåned = beregningsperiode.getSatsbeløp().roundToInt(),
                epsFribeløp = beregningsperiode.getFribeløpForEps().roundToInt(),
                fradrag = FradragForBrev(
                    bruker = BrukerFradragBenyttetIBeregningsperiode(beregningsperiode.fradrag()).fradrag,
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
    private fun finnFradragForEps(beregningsperiode: EkvivalenteMånedsberegninger): FradragForBrev.Eps {
        // finn alle fradrag saksbehandler la inn som gjelder for perioden
        val epsFradragFraSaksbehandler = EpsFradragFraSaksbehandlerIBeregningsperiode(
            // hentet fra fradragene saksbehandler la inn
            beregning.getFradrag(),
            beregningsperiode.periode,
        ).fradrag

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
}
