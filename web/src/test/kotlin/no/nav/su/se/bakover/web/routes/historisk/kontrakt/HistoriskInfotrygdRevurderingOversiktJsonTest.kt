package no.nav.su.se.bakover.web.routes.historisk.kontrakt

import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingStatus
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.test.historisk.HistoriskInfotrygdOppdragTestdata
import no.nav.su.se.bakover.web.Frontendkontrakt
import no.nav.su.se.bakover.web.routes.historisk.toOversiktResponse
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.skyscreamer.jsonassert.JSONAssert
import java.util.UUID

@Frontendkontrakt
internal class HistoriskInfotrygdRevurderingOversiktJsonTest {
    private val data = HistoriskInfotrygdOppdragTestdata

    @ParameterizedTest
    @CsvSource("YTELSE, ENDRING", "OPPHØR, OPPHØR")
    fun `oversikten har vedtaksreferanse med type eller null`(
        beregningsutfall: HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall,
        type: String,
    ) {
        val behandling = data.revurdering()
        val rad = HistoriskInfotrygdRevurderingOversiktsrad(
            id = behandling.id,
            sakId = behandling.sakId,
            periode = behandling.periode,
            status = HistoriskInfotrygdRevurderingStatus.IVERKSATT,
            saksbehandler = behandling.saksbehandler,
            avslutningsbegrunnelse = null,
            opprettet = behandling.opprettet,
            oppdatert = behandling.oppdatert,
            vedtak = null,
        )
        val vedtak = HistoriskInfotrygdRevurderingOversiktsrad.Vedtaksreferanse(
            id = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            iverksatt = data.tidspunkt,
            beregningsutfall = beregningsutfall,
        )

        fun forventetRad(vedtakJson: String) = """
            {
              "id": "${behandling.id.value}",
              "sakId": "${behandling.sakId}",
              "periode": {"fraOgMed":"2018-01-01","tilOgMed":"2018-02-28"},
              "status": "IVERKSATT",
              "saksbehandler": "S123456",
              "avslutningsbegrunnelse": null,
              "opprettet": "2026-11-13T10:00:00Z",
              "oppdatert": "2026-11-13T10:00:00Z",
              "vedtak": $vedtakJson
            }
        """.trimIndent()

        JSONAssert.assertEquals(forventetRad("null"), serialize(rad.toOversiktResponse()), true)
        JSONAssert.assertEquals(
            forventetRad("""{"id":"${vedtak.id.value}","iverksatt":"2026-11-13T10:00:00Z","type":"$type"}"""),
            serialize(rad.copy(vedtak = vedtak).toOversiktResponse()),
            true,
        )
    }
}
