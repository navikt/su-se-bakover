
package no.nav.su.se.bakover.web.routes.klage

import arrow.core.left
import arrow.core.right
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.domain.klage.KunneIkkeOppdatereKlagebrev
import no.nav.su.se.bakover.domain.klage.OpprettetKlage
import no.nav.su.se.bakover.service.klage.KlageService
import no.nav.su.se.bakover.test.avvistKlageTilAttestering
import no.nav.su.se.bakover.test.jwt.DEFAULT_IDENT
import no.nav.su.se.bakover.test.vurdertKlageTilAttestering
import no.nav.su.se.bakover.web.TestServicesBuilder
import no.nav.su.se.bakover.web.defaultRequest
import no.nav.su.se.bakover.web.routes.sak.SAK_PATH
import no.nav.su.se.bakover.web.testSusebakoverWithMockedDb
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.skyscreamer.jsonassert.JSONAssert
import java.util.UUID

internal class OppdaterKlagebrevTest {

    @Test
    fun `attestant kan oppdatere brevtekst for begge klagevariantene`() {
        val fritekst = "Rettet brevtekst"
        val attestant = NavIdentBruker.Attestant(DEFAULT_IDENT)

        listOf(
            avvistKlageTilAttestering().second,
            vurdertKlageTilAttestering().second,
        ).forEach { klage ->
            withClue(klage::class.simpleName) {
                val oppdatertKlage = klage.oppdaterFritekstTilBrev(fritekst)
                val klageServiceMock = mock<KlageService> {
                    on {
                        oppdaterFritekstTilBrev(any(), any(), any(), any())
                    } doReturn oppdatertKlage.right()
                }
                val uri =
                    "$SAK_PATH/${klage.sakId}/klager/${klage.id.value}/brev/fritekst"

                testApplication {
                    application {
                        testSusebakoverWithMockedDb(
                            services = TestServicesBuilder.services()
                                .copy(klageService = klageServiceMock),
                        )
                    }

                    defaultRequest(
                        HttpMethod.Post,
                        uri,
                        listOf(Brukerrolle.Attestant),
                    ) {
                        setBody(serialize(OppdaterKlagebrevBody(fritekst)))
                    }.apply {
                        status shouldBe HttpStatusCode.OK
                        contentType() shouldBe ContentType.Application.Json
                        JSONAssert.assertEquals(
                            serialize(oppdatertKlage.toJson()),
                            bodyAsText(),
                            true,
                        )
                    }

                    verify(klageServiceMock).oppdaterFritekstTilBrev(
                        sakId = klage.sakId,
                        klageId = klage.id,
                        attestant = attestant,
                        fritekst = fritekst,
                    )
                    verifyNoMoreInteractions(klageServiceMock)
                }
            }
        }
    }

    @Test
    fun `brevredigering krever innlogging og attestantrolle`() {
        val uri =
            "$SAK_PATH/${UUID.randomUUID()}/klager/${UUID.randomUUID()}/brev/fritekst"

        listOf(
            emptyList<Brukerrolle>() to HttpStatusCode.Unauthorized,
            listOf(Brukerrolle.Saksbehandler) to HttpStatusCode.Forbidden,
            listOf(Brukerrolle.Veileder) to HttpStatusCode.Forbidden,
            listOf(Brukerrolle.Drift) to HttpStatusCode.Forbidden,
        ).forEach { (roller, forventetStatus) ->
            withClue("Roller: $roller") {
                val klageServiceMock = mock<KlageService>()

                testApplication {
                    application {
                        testSusebakoverWithMockedDb(
                            services = TestServicesBuilder.services()
                                .copy(klageService = klageServiceMock),
                        )
                    }

                    defaultRequest(HttpMethod.Post, uri, roller) {
                        setBody(
                            serialize(OppdaterKlagebrevBody("Rettet brevtekst")),
                        )
                    }.apply {
                        status shouldBe forventetStatus
                    }

                    verifyNoInteractions(klageServiceMock)
                }
            }
        }
    }

    @Test
    fun `servicefeil gir riktig HTTP-respons`() {
        val sakId = UUID.randomUUID()
        val klageId = behandling.klage.domain.KlageId.generer()
        val uri = "$SAK_PATH/$sakId/klager/${klageId.value}/brev/fritekst"
        val fritekst = "Rettet brevtekst"
        val attestant = NavIdentBruker.Attestant(DEFAULT_IDENT)

        val feiltilfeller: List<
            Triple<KunneIkkeOppdatereKlagebrev, HttpStatusCode, String>,
            > = listOf(
            Triple(
                KunneIkkeOppdatereKlagebrev.FantIkkeKlage,
                HttpStatusCode.NotFound,
                """{"message":"Fant ikke klage","code":"fant_ikke_klage"}""",
            ),
            Triple(
                KunneIkkeOppdatereKlagebrev.UgyldigTilstand(OpprettetKlage::class),
                HttpStatusCode.BadRequest,
                """{"message":"Brevteksten kan bare endres når klagen er til attestering","code":"ugyldig_tilstand"}""",
            ),
            Triple(
                KunneIkkeOppdatereKlagebrev.AttestantOgSaksbehandlerKanIkkeVæreSammePerson,
                HttpStatusCode.Forbidden,
                """{"message":"Attestant og saksbehandler kan ikke være samme person","code":"attestant_og_saksbehandler_kan_ikke_være_samme_person"}""",
            ),
        )

        feiltilfeller.forEach { (feil, forventetStatus, forventetBody) ->
            withClue(feil) {
                val klageServiceMock = mock<KlageService> {
                    on {
                        oppdaterFritekstTilBrev(any(), any(), any(), any())
                    } doReturn feil.left()
                }

                testApplication {
                    application {
                        testSusebakoverWithMockedDb(
                            services = TestServicesBuilder.services()
                                .copy(klageService = klageServiceMock),
                        )
                    }

                    defaultRequest(
                        HttpMethod.Post,
                        uri,
                        listOf(Brukerrolle.Attestant),
                    ) {
                        setBody(serialize(OppdaterKlagebrevBody(fritekst)))
                    }.apply {
                        status shouldBe forventetStatus
                        contentType() shouldBe ContentType.Application.Json
                        JSONAssert.assertEquals(
                            forventetBody,
                            bodyAsText(),
                            true,
                        )
                    }

                    verify(klageServiceMock).oppdaterFritekstTilBrev(
                        sakId = sakId,
                        klageId = klageId,
                        attestant = attestant,
                        fritekst = fritekst,
                    )
                    verifyNoMoreInteractions(klageServiceMock)
                }
            }
        }
    }
}
