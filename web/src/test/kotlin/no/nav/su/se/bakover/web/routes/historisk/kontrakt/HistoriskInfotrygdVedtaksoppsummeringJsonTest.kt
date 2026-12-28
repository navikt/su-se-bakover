package no.nav.su.se.bakover.web.routes.historisk.kontrakt

import arrow.core.left
import arrow.core.right
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdAttestering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksoppsummering
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.test.historisk.HistoriskInfotrygdOppdragTestdata
import no.nav.su.se.bakover.web.Frontendkontrakt
import no.nav.su.se.bakover.web.TestServicesBuilder
import no.nav.su.se.bakover.web.defaultRequest
import no.nav.su.se.bakover.web.routes.historisk.HISTORISK_ALDERSSAK_PATH
import no.nav.su.se.bakover.web.testSusebakoverWithMockedDb
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.skyscreamer.jsonassert.JSONAssert
import person.domain.KunneIkkeHentePerson
import person.domain.PersonService
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import vilkår.inntekt.domain.grunnlag.Fradragstype
import java.math.BigDecimal
import java.util.UUID

@Frontendkontrakt
internal class HistoriskInfotrygdVedtaksoppsummeringJsonTest {
    private val behandling = HistoriskInfotrygdOppdragTestdata.revurdering()
    private val fnr = Fnr("12345678910")
    private val sakInfo = SakInfo(behandling.sakId, Saksnummer(2021L), fnr, Sakstype.ALDER)
    private val vedtakId = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID())
    private val attestering = HistoriskInfotrygdAttestering.Godkjent(
        NavIdentBruker.Attestant("A123456"),
        Tidspunkt.parse("2026-12-22T16:00:00Z"),
    )
    private val iverksatt = Tidspunkt.parse("2026-12-22T17:17:00Z")

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `returnerer avtalt vedtaksoppsummering for endring og opphør`(opphør: Boolean) {
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn Unit.right()
        }
        val service = service(oppsummering(opphør))
        val type = if (opphør) "OPPHØR" else "ENDRING"
        val resultat = if (opphør) "OPPHØR" else "YTELSE"
        val vedtattStønad = if (opphør) 0 else 14_500
        val opphørsgrunn = if (opphør) "\"MANGLENDE_DOKUMENTASJON\"" else "null"

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                )
            }
            val rolle = if (opphør) Brukerrolle.Attestant else Brukerrolle.Saksbehandler
            val svar = defaultRequest(HttpMethod.Get, oppsummeringssti(vedtakId.value), listOf(rolle))

            svar.status shouldBe HttpStatusCode.OK
            JSONAssert.assertEquals(
                """
                {
                  "id": "${vedtakId.value}",
                  "revurderingId": "${behandling.id.value}",
                  "sakId": "${behandling.sakId}",
                  "type": "$type",
                  "periode": {"fraOgMed":"2018-01-01","tilOgMed":"2018-01-31"},
                  "iverksatt": "$iverksatt",
                  "saksbehandler": {"navIdent":"S123456"},
                  "attestering": {"navIdent":"A123456","tidspunkt":"${attestering.tidspunkt}"},
                  "måneder": [{
                    "måned": "2018-01",
                    "resultat": "$resultat",
                    "bosituasjon": "ENSLIG",
                    "sats": 15000,
                    "fradrag": [{
                      "type": "Arbeidsinntekt",
                      "beskrivelse": null,
                      "månedsbeløp": 500,
                      "utenlandskInntekt": null,
                      "tilhører": "BRUKER"
                    }],
                    "vedtattStønad": $vedtattStønad,
                    "opphørsgrunn": $opphørsgrunn
                  }]
                }
                """.trimIndent(),
                svar.bodyAsText(),
                true,
            )
        }
        verify(service).hentVedtaksoppsummeringMedSakInfo(vedtakId)
        verify(personService).sjekkTilgangTilPerson(fnr, Sakstype.ALDER)
    }

    @Test
    fun `behandlings-ID gir ikke vedtaksoppsummering og manglende sakstilgang gir 403`() {
        val service = service(oppsummering(opphør = false))
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
        }

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                )
            }
            val roller = listOf(Brukerrolle.Saksbehandler)
            defaultRequest(HttpMethod.Get, oppsummeringssti(behandling.id.value), roller).status shouldBe HttpStatusCode.NotFound
            defaultRequest(HttpMethod.Get, oppsummeringssti(vedtakId.value), roller).status shouldBe HttpStatusCode.Forbidden
        }
        verify(personService).sjekkTilgangTilPerson(fnr, Sakstype.ALDER)
    }

    private fun oppsummeringssti(id: UUID) = "$HISTORISK_ALDERSSAK_PATH/vedtak/$id/oppsummering"

    private fun service(vedtak: HistoriskInfotrygdVedtaksoppsummering): HistoriskInfotrygdRevurderingService = mock {
        on { hentVedtaksoppsummeringMedSakInfo(vedtakId) } doReturn (sakInfo to vedtak)
    }

    private fun oppsummering(opphør: Boolean): HistoriskInfotrygdVedtaksoppsummering {
        val måned = HistoriskInfotrygdOppdragTestdata.januar
        return HistoriskInfotrygdVedtaksoppsummering(
            id = vedtakId,
            revurderingId = behandling.id,
            sakId = behandling.sakId,
            iverksatt = iverksatt,
            saksbehandler = behandling.saksbehandler,
            attestering = attestering,
            måneder = listOf(
                HistoriskInfotrygdVedtaksoppsummering.Månedsresultat(
                    måned = måned,
                    resultat = if (opphør) Beregningsutfall.OPPHØR else Beregningsutfall.YTELSE,
                    bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG,
                    sats = BigDecimal(15_000),
                    fradrag = listOf(
                        FradragForMåned(
                            fradragstype = Fradragstype.Arbeidsinntekt,
                            månedsbeløp = 500.0,
                            måned = måned,
                            utenlandskInntekt = null,
                            tilhører = FradragTilhører.BRUKER,
                        ),
                    ),
                    vedtattStønad = if (opphør) BigDecimal.ZERO else BigDecimal(14_500),
                    opphørsgrunn = if (opphør) Opphørsgrunn.MANGLENDE_DOKUMENTASJON else null,
                ),
            ),
        )
    }
}
