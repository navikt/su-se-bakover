package no.nav.su.se.bakover.domain.historisk.revurdering

import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import java.math.BigDecimal
import java.util.UUID

data class HistoriskInfotrygdVedtaksoppsummering(
    val id: HistoriskInfotrygdRevurderingsvedtakId,
    val revurderingId: HistoriskInfotrygdRevurderingId,
    val sakId: UUID,
    val iverksatt: Tidspunkt,
    val saksbehandler: NavIdentBruker.Saksbehandler,
    val attestering: HistoriskInfotrygdAttestering.Godkjent,
    val måneder: List<Månedsresultat>,
) {
    val periode: Periode = Periode.create(måneder.first().måned.fraOgMed, måneder.last().måned.tilOgMed)
    val beregningsutfall: Beregningsutfall = måneder.first().resultat

    data class Månedsresultat(
        val måned: Måned,
        val resultat: Beregningsutfall,
        val bosituasjon: HistoriskInfotrygdRevurderingsbosituasjon?,
        val sats: BigDecimal?,
        val fradrag: List<FradragForMåned>?,
        val vedtattStønad: BigDecimal?,
        val opphørsgrunn: Opphørsgrunn?,
    )
}
