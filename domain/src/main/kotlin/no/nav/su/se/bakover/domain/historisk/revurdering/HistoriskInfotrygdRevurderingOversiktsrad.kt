package no.nav.su.se.bakover.domain.historisk.revurdering

import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Periode
import java.util.UUID

data class HistoriskInfotrygdRevurderingOversiktsrad(
    val id: HistoriskInfotrygdRevurderingId,
    val sakId: UUID,
    val periode: Periode,
    val status: HistoriskInfotrygdRevurderingStatus,
    val saksbehandler: NavIdentBruker.Saksbehandler,
    val avslutningsbegrunnelse: String?,
    val opprettet: Tidspunkt,
    val oppdatert: Tidspunkt,
    val vedtak: Vedtaksreferanse?,
) {
    data class Vedtaksreferanse(
        val id: HistoriskInfotrygdRevurderingsvedtakId,
        val iverksatt: Tidspunkt,
        val beregningsutfall: Beregningsutfall,
    )

    enum class Beregningsutfall {
        YTELSE,
        OPPHØR,
    }
}
