package no.nav.su.se.bakover.domain.historisk.revurdering.brev

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.domain.brev.beregning.slåSammenLikePerioder
import no.nav.su.se.bakover.domain.brev.beregning.toMånedsfradragPerType
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdAttestering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.beregnFradragEtterEpsRegler
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import satser.domain.historisk.HistoriskInfotrygdSats
import vilkår.common.domain.slåSammenLikePerioder
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import java.math.BigDecimal
import java.math.RoundingMode

fun HistoriskInfotrygdRevurdering.lagVedtaksbrevkommando(
    sakInfo: SakInfo,
): Either<KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando, HistoriskInfotrygdRevurderingBrevCommand> {
    val beregning = beregning
        ?: return KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando.ManglerBeregning.left()
    val fritekst = vedtaksbrevFritekst?.takeIf { it.isNotBlank() }
        ?: return KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando.ManglerFritekst.left()

    val resultater = beregning.månedsresultater.values.toList()
    val beregningsperioder = resultater.map { it.tilBeregningsperiode() }
    val satsoversikt = resultater.tilSatsoversikt()
    val harEktefelle = resultater.any { it.bosituasjon.harEktefelle() }
    val attestant = attesteringer.filterIsInstance<HistoriskInfotrygdAttestering.Godkjent>().lastOrNull()?.attestant

    return if (beregning.erOpphør) {
        HistoriskInfotrygdRevurderingBrevCommand.Opphør(
            fødselsnummer = sakInfo.fnr,
            saksnummer = sakInfo.saksnummer,
            saksbehandler = saksbehandler,
            attestant = attestant,
            beregningsperioder = beregningsperioder,
            fritekst = fritekst,
            harEktefelle = harEktefelle,
            satsoversikt = satsoversikt,
            opphørsgrunner = resultater
                .filterIsInstance<HistoriskInfotrygdRevurdertMånedsresultat.Opphør>()
                .map { it.opphørsgrunn }
                .distinct(),
            opphørsperiode = periode,
            halvtGrunnbeløp = requireNotNull(HistoriskInfotrygdSats.halvtGrunnbeløpPerÅrAvrundet(periode.fraOgMed)) {
                "Mangler grunnbeløp for ${periode.fraOgMed}"
            },
        )
    } else {
        HistoriskInfotrygdRevurderingBrevCommand.Inntekt(
            fødselsnummer = sakInfo.fnr,
            saksnummer = sakInfo.saksnummer,
            saksbehandler = saksbehandler,
            attestant = attestant,
            beregningsperioder = beregningsperioder,
            fritekst = fritekst,
            harEktefelle = harEktefelle,
            satsoversikt = satsoversikt,
        )
    }.right()
}

private fun HistoriskInfotrygdRevurdertMånedsresultat.tilBeregningsperiode(): BeregningsperiodeBrev {
    val ytelse = when (this) {
        is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> beløp
        is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> BigDecimal.ZERO
    }
    val beregnedeFradrag = fradrag.beregnFradragEtterEpsRegler(bosituasjon, sats, epsFribeløp)
    val epsFradrag = fradrag.filter { it.tilhører == FradragTilhører.EPS }
    val brukerEpsFradrag = beregnedeFradrag.epsFradrag.signum() != 0
    return BeregningsperiodeBrev(
        ytelsePerMåned = ytelse.avrundetTilInt(),
        satsbeløpPerMåned = sats.avrundetTilInt(),
        epsFribeløp = epsFribeløp.avrundetTilInt(),
        fradrag = FradragForBrev(
            bruker = fradrag
                .filter { it.tilhører == FradragTilhører.BRUKER }
                .toMånedsfradragPerType(),
            eps = FradragForBrev.Eps(
                fradrag = if (brukerEpsFradrag) epsFradrag.toMånedsfradragPerType() else emptyList(),
                harFradragMedSumSomErLavereEnnFribeløp =
                !brukerEpsFradrag && epsFradrag.isNotEmpty() && bosituasjon.harEktefelle(),
            ),
        ),
        periode = måned.tilPeriode(),
        satskategori = bosituasjon.tilSatskategori(),
    )
}

private fun List<HistoriskInfotrygdRevurdertMånedsresultat>.tilSatsoversikt(): Satsoversikt =
    Satsoversikt(
        map {
            SatsperiodeBrev(
                periode = it.måned,
                kategori = it.bosituasjon.tilSatskategori(),
                satsBeløp = it.sats.avrundetTilInt(),
                satsGrunn = it.bosituasjon.satsgrunn(),
                historiskSatkategori = it.bosituasjon.historiskSatskategori(),
            )
        }.slåSammenLikePerioder(),
    )

private fun BigDecimal.avrundetTilInt(): Int = setScale(0, RoundingMode.HALF_UP).intValueExact()

private fun HistoriskInfotrygdRevurderingsbosituasjon.harEktefelle(): Boolean =
    this == HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67 ||
        this == HistoriskInfotrygdRevurderingsbosituasjon.EPS_OVER_67 ||
        this == HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING

private fun HistoriskInfotrygdRevurderingsbosituasjon.tilSatskategori(): Satskategori = when (this) {
    HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG -> Satskategori.HØY
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67,
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_OVER_67,
    HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG_MED_BOFELLESSKAP,
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING,
    -> Satskategori.ORDINÆR
}

private fun HistoriskInfotrygdRevurderingsbosituasjon.satsgrunn(): Satsgrunn = when (this) {
    HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG -> Satsgrunn.ENSLIG
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67 -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_OVER_67 -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_67_ELLER_ELDRE
    HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG_MED_BOFELLESSKAP -> Satsgrunn.DELER_BOLIG_MED_VOKSNE_BARN_ELLER_ANNEN_VOKSEN
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING
}

sealed interface KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando {
    data object ManglerBeregning : KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando
    data object ManglerFritekst : KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando
}
