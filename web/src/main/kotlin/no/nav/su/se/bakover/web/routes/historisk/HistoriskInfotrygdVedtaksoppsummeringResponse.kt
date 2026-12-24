package no.nav.su.se.bakover.web.routes.historisk

import no.nav.su.se.bakover.common.infrastructure.PeriodeJson
import no.nav.su.se.bakover.common.infrastructure.PeriodeJson.Companion.toJson
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksoppsummering
import vilkår.common.domain.Opphørsgrunn
import java.math.BigDecimal
import java.util.UUID

internal data class HistoriskInfotrygdVedtaksoppsummeringResponse(
    val id: UUID,
    val revurderingId: UUID,
    val sakId: UUID,
    val type: String,
    val periode: PeriodeJson,
    val iverksatt: String,
    val saksbehandler: Saksbehandler,
    val attestering: Attestering,
    val måneder: List<Månedsresultat>,
) {
    data class Saksbehandler(val navIdent: String)

    data class Attestering(val navIdent: String, val tidspunkt: String)

    data class Månedsresultat(
        val måned: String,
        val resultat: Beregningsutfall,
        val bosituasjon: HistoriskInfotrygdRevurderingsbosituasjon?,
        val sats: BigDecimal?,
        val fradrag: List<HistoriskInfotrygdFradragForMånedResponse>?,
        val vedtattStønad: BigDecimal?,
        val opphørsgrunn: Opphørsgrunn?,
    )
}

internal fun HistoriskInfotrygdVedtaksoppsummering.toResponse() = HistoriskInfotrygdVedtaksoppsummeringResponse(
    id = id.value,
    revurderingId = revurderingId.value,
    sakId = sakId,
    type = beregningsutfall.tilVedtakstype().toString(),
    periode = periode.toJson(),
    iverksatt = iverksatt.toString(),
    saksbehandler = HistoriskInfotrygdVedtaksoppsummeringResponse.Saksbehandler(saksbehandler.navIdent),
    attestering = HistoriskInfotrygdVedtaksoppsummeringResponse.Attestering(
        attestering.attestant.navIdent,
        attestering.tidspunkt.toString(),
    ),
    måneder = måneder.map {
        HistoriskInfotrygdVedtaksoppsummeringResponse.Månedsresultat(
            måned = it.måned.toString(),
            resultat = it.resultat,
            bosituasjon = it.bosituasjon,
            sats = it.sats,
            fradrag = it.fradrag?.map { fradrag -> fradrag.toResponse() },
            vedtattStønad = it.vedtattStønad,
            opphørsgrunn = it.opphørsgrunn,
        )
    },
)
