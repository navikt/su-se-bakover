package no.nav.su.se.bakover.web.routes.historisk.kontrakt

import com.fasterxml.jackson.databind.JsonNode
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingMedVedtak
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingStatus
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksbrevvalg
import no.nav.su.se.bakover.domain.historisk.revurdering.IverksatteMånedsresultater
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdSimulering
import no.nav.su.se.bakover.test.historisk.HistoriskInfotrygdOppdragTestdata
import no.nav.su.se.bakover.web.Frontendkontrakt
import no.nav.su.se.bakover.web.routes.historisk.toOversiktResponse
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import java.math.BigDecimal
import java.util.UUID

@Frontendkontrakt
internal class HistoriskInfotrygdRevurderingOversiktJsonTest {
    private val data = HistoriskInfotrygdOppdragTestdata

    @Test
    fun `oversikten beholder behandlingsfeltene og viser null når det ikke finnes et vedtak`() {
        val behandling = data.revurdering().copy(
            status = HistoriskInfotrygdRevurderingStatus.IVERKSATT,
            vedtaksbrevvalg = HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND,
        )
        val oversikt = HistoriskInfotrygdRevurderingMedVedtak(behandling, vedtak = null)

        JSONAssert.assertEquals(
            """
            {
              "id": "${behandling.id.value}",
              "sakId": "${behandling.sakId}",
              "periode": {"fraOgMed":"2018-01-01","tilOgMed":"2018-02-28"},
              "status": "IVERKSATT",
              "saksbehandler": "S123456",
              "avslutningsbegrunnelse": null,
              "vedtaksbrevvalg": "IKKE_SEND",
              "vedtaksbrevFritekst": null,
              "forhåndsvarsel": {"status":"IKKE_VALGT","fritekst":null,"tidspunkt":null,"erUtdatert":false},
              "sperregrunnerForAttestering": ["MANGLER_GYLDIG_FORHANDSVARSEL","MANGLER_SIMULERING"],
              "simulering": null,
              "opprettet": "2026-11-13T10:00:00Z",
              "oppdatert": "2026-11-13T10:00:00Z",
              "vedtak": null
            }
            """.trimIndent(),
            serialize(oversikt.toOversiktResponse()),
            true,
        )
    }

    @Test
    fun `vedtak uten brev viser beløp fra vedtakets beregning for hver måned`() {
        val simulertBeregning = data.beregning(beløp = BigDecimal(9_500))
        val behandling = data.revurdering(beregning = simulertBeregning).copy(
            status = HistoriskInfotrygdRevurderingStatus.IVERKSATT,
            vedtaksbrevvalg = HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND,
            simulering = HistoriskInfotrygdSimulering(
                grunnlag = simulertBeregning,
                simuleringsperiode = data.periode,
                simulert = data.tidspunkt,
                harEksisterendeSuOppdrag = false,
                respons = data.simuleringsrespons(Fnr("12345678910")),
                tidligereVedtaksbeløp = data.periode.måneder().associateWith { data.gammeltBeløp },
            ),
        )
        val vedtak = IverksatteMånedsresultater(
            vedtakId = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            iverksatt = data.tidspunkt.plusUnits(1),
            månedsresultater = data.beregning(beløp = BigDecimal(12_500), periode = data.januar).månedsresultater +
                data.beregning(beløp = BigDecimal(13_000), periode = data.februar).månedsresultater,
        )

        val oversikt = HistoriskInfotrygdRevurderingMedVedtak(behandling, vedtak)
        val svar = deserialize<JsonNode>(serialize(oversikt.toOversiktResponse()))
        JSONAssert.assertEquals(
            """
            {
              "id": "${vedtak.vedtakId.value}",
              "iverksatt": "${vedtak.iverksatt}",
              "resultat": "Etterbetaling",
              "måneder": [
                {"måned": "2018-01", "beløp": 12500},
                {"måned": "2018-02", "beløp": 13000}
              ]
            }
            """.trimIndent(),
            svar.get("vedtak").toString(),
            true,
        )
    }

    @Test
    fun `opphørsvedtak viser null kroner for vedtatt måned`() {
        val beregning = data.beregning(opphør = true, periode = data.januar)
        val behandling = data.revurdering(gjeldende = data.gjeldende(periode = data.januar), beregning = beregning)
        val vedtak = IverksatteMånedsresultater(
            vedtakId = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            iverksatt = data.tidspunkt,
            månedsresultater = beregning.månedsresultater,
        )

        val oversikt = HistoriskInfotrygdRevurderingMedVedtak(behandling, vedtak)
        val svar = deserialize<JsonNode>(serialize(oversikt.toOversiktResponse()))
        JSONAssert.assertEquals(
            """
            {
              "id": "${vedtak.vedtakId.value}",
              "iverksatt": "2026-11-13T10:00:00Z",
              "resultat": "Opphør",
              "måneder": [{"måned": "2018-01", "beløp": 0}]
            }
            """.trimIndent(),
            svar.get("vedtak").toString(),
            true,
        )
    }
}
