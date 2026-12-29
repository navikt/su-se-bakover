package no.nav.su.se.bakover.web.routes.person

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import io.kotest.matchers.shouldBe
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod.Companion.Post
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpStatusCode.Companion.Forbidden
import io.ktor.http.HttpStatusCode.Companion.NotFound
import io.ktor.http.HttpStatusCode.Companion.OK
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.client.stubs.person.PersonOppslagStub
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.infrastructure.web.ErrorJson
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.test.applicationConfig
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.web.TestClientsBuilder
import no.nav.su.se.bakover.web.TestServicesBuilder
import no.nav.su.se.bakover.web.defaultRequest
import no.nav.su.se.bakover.web.routes.person.PersonResponseJson.Companion.toJson
import no.nav.su.se.bakover.web.services.AccessCheckProxy
import no.nav.su.se.bakover.web.testSusebakoverWithMockedDb
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.skyscreamer.jsonassert.JSONAssert
import person.domain.BorPåAdresse
import person.domain.BorPåAdresseRequest
import person.domain.KunneIkkeHenteBorPåAdresse
import person.domain.KunneIkkeHentePerson
import person.domain.PersonOppslag
import person.domain.PersonService

internal class PersonRoutesKtTest {

    private val testIdent = "12345678910"
    private val person = PersonOppslagStub().personMedSkjermingOgKontaktinfo(Fnr(testIdent), Sakstype.UFØRE).getOrFail()
    private val gyldigRequest = PersonSøkBody(fnr = testIdent, sakstype = Sakstype.UFØRE.value)

    private val services = TestServicesBuilder.services()

    @Test
    fun `validerer første ugyldige felt før personoppslag`() {
        val personService = mock<PersonService>()
        val ugyldigSakstype = "ukjent"
        val ugyldigFnr = "ugyldig"
        val ugyldigFnrFeil = ErrorJson(
            "Inneholder ikke et gyldig fødselsnummer",
            "ikke_gyldig_fødselsnummer",
        )
        val ugyldigSakstypeFeil = ErrorJson("Ugyldig sakstype", "ugyldig_sakstype")
        val tilfeller = listOf(
            gyldigRequest.copy(fnr = ugyldigFnr) to ugyldigFnrFeil,
            gyldigRequest.copy(sakstype = ugyldigSakstype) to ugyldigSakstypeFeil,
            PersonSøkBody(ugyldigFnr, ugyldigSakstype) to ugyldigFnrFeil,
        )
        testApplication {
            application {
                testSusebakoverWithMockedDb(services = services.copy(person = personService))
            }
            listOf("$PERSON_PATH/søk", "$PERSON_PATH/bor-paa-adresse").forEach { path ->
                tilfeller.forEach { (body, forventetFeil) ->
                    defaultRequest(Post, path, listOf(Brukerrolle.Saksbehandler)) {
                        setBody(serialize(body))
                    }.apply {
                        status shouldBe HttpStatusCode.BadRequest
                        deserialize<ErrorJson>(bodyAsText()) shouldBe forventetFeil
                    }
                }
            }
        }
        verifyNoInteractions(personService)
    }

    @Test
    fun `avviser roller uten tilgang før personoppslag`() {
        val personService = mock<PersonService>()
        val avvisteKall = listOf(
            "$PERSON_PATH/søk" to Brukerrolle.Drift,
            "$PERSON_PATH/bor-paa-adresse" to Brukerrolle.Drift,
            "$PERSON_PATH/bor-paa-adresse" to Brukerrolle.Veileder,
        )

        testApplication {
            application {
                testSusebakoverWithMockedDb(services = services.copy(person = personService))
            }
            avvisteKall.forEach { (path, rolle) ->
                defaultRequest(Post, path, listOf(rolle)) {
                    setBody(serialize(gyldigRequest))
                }.apply {
                    status shouldBe Forbidden
                    deserialize<ErrorJson>(bodyAsText()).code shouldBe "mangler_rolle"
                }
            }
        }
        verifyNoInteractions(personService)
    }

    @Test
    fun `får ikke hente persondata uten å være innlogget`() {
        testApplication {
            application {
                testSusebakoverWithMockedDb()
            }

            client.post("$PERSON_PATH/søk") {
                setBody(serialize(gyldigRequest))
            }.apply {
                status shouldBe HttpStatusCode.Unauthorized
            }
        }
    }

    @Test
    fun `bad request ved ugyldig fnr`() {
        testApplication {
            application {
                testSusebakoverWithMockedDb()
            }
            defaultRequest(Post, "$PERSON_PATH/søk", listOf(Brukerrolle.Veileder)) {
                setBody(serialize(PersonSøkBody(fnr = "qwertyuiopå", sakstype = Sakstype.UFØRE.value)))
            }.apply {
                status shouldBe HttpStatusCode.BadRequest
                JSONAssert.assertEquals(
                    """
                  {
                  "message": "Inneholder ikke et gyldig fødselsnummer",
                  "code": "ikke_gyldig_fødselsnummer"
                  }
                    """.trimIndent(),
                    bodyAsText(),
                    true,
                )
            }
        }
    }

    @Test
    fun `kan hente data gjennom PersonOppslag`() {
        val personServiceMock = mock<PersonService> { on { hentPersonMedSkjermingOgKontaktinfo(any(), any()) } doReturn person.right() }
        val accessCheckProxyMock =
            mock<AccessCheckProxy> { on { proxy() } doReturn services.copy(person = personServiceMock) }
        val expectedResponse = person.toJson(fixedClock)

        testApplication {
            application {
                testSusebakoverWithMockedDb(clock = fixedClock, accessCheckProxy = accessCheckProxyMock)
            }
            listOf(Brukerrolle.Saksbehandler, Brukerrolle.Attestant, Brukerrolle.Veileder).forEach { rolle ->
                defaultRequest(Post, "$PERSON_PATH/søk", listOf(rolle)) {
                    setBody(serialize(gyldigRequest))
                }.apply {
                    status shouldBe OK
                    deserialize<PersonResponseJson>(bodyAsText()) shouldBe expectedResponse
                }
            }
        }
    }

    @Test
    fun `saksbehandler og attestant kan hente personer på adresse`() {
        val adresse = BorPåAdresse(søktAdresse = "Testveien 1", treff = emptyList())
        val personService = mock<PersonService> {
            on { borPåAdresse(any(), any()) } doReturn adresse.right()
        }
        val accessCheckProxy = mock<AccessCheckProxy> {
            on { proxy() } doReturn services.copy(person = personService)
        }
        val forventetResponse = adresse.toJson()

        testApplication {
            application {
                testSusebakoverWithMockedDb(accessCheckProxy = accessCheckProxy)
            }
            listOf(Brukerrolle.Saksbehandler, Brukerrolle.Attestant).forEach { rolle ->
                defaultRequest(Post, "$PERSON_PATH/bor-paa-adresse", listOf(rolle)) {
                    setBody(serialize(gyldigRequest))
                }.apply {
                    status shouldBe OK
                    deserialize<BorPåAdresseJson>(bodyAsText()) shouldBe forventetResponse
                }
            }
        }
    }

    @Test
    fun `skal svare med 500 hvis ukjent feil`() {
        val clients =
            TestClientsBuilder(fixedClock, mock { on { utbetaling } doReturn mock() }).build(applicationConfig()).copy(
                personOppslag = object : PersonOppslag {
                    override fun person(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembrukerUtenCache(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun bostedsadresseMedMetadataForSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                        KunneIkkeHentePerson.Ukjent.left()
                    override fun aktørIdMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")

                    override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) = KunneIkkeHentePerson.Ukjent.left()
                    override fun borPåAdresse(
                        borPåAdresseRequest: BorPåAdresseRequest,
                        sakstype: Sakstype,
                    ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> = throw RuntimeException("Skal ikke kalles på")
                },
            )

        testApplication {
            application {
                testSusebakoverWithMockedDb(clients = clients)
            }
            defaultRequest(Post, "$PERSON_PATH/søk", listOf(Brukerrolle.Veileder)) {
                setBody(serialize(gyldigRequest))
            }.apply {
                status shouldBe HttpStatusCode.InternalServerError
                JSONAssert.assertEquals(
                    """
                  {
                  "message": "Feil ved oppslag på person",
                  "code": "feil_ved_oppslag_person"
                  }
                    """.trimIndent(),
                    bodyAsText(),
                    true,
                )
            }
        }
    }

    @Test
    fun `skal svare med 404 hvis person ikke funnet`() {
        val clients =
            TestClientsBuilder(fixedClock, mock { on { utbetaling } doReturn mock() }).build(applicationConfig()).copy(
                personOppslag = object : PersonOppslag {
                    override fun person(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembrukerUtenCache(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun bostedsadresseMedMetadataForSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                        KunneIkkeHentePerson.FantIkkePerson.left()
                    override fun aktørIdMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")

                    override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) = KunneIkkeHentePerson.FantIkkePerson.left()
                    override fun borPåAdresse(
                        borPåAdresseRequest: BorPåAdresseRequest,
                        sakstype: Sakstype,
                    ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> = throw RuntimeException("Skal ikke kalles på")
                },
            )

        testApplication {
            application {
                testSusebakoverWithMockedDb(clients = clients)
            }
            defaultRequest(Post, "$PERSON_PATH/søk", listOf(Brukerrolle.Veileder)) {
                setBody(serialize(gyldigRequest))
            }.apply {
                this.status shouldBe NotFound
                JSONAssert.assertEquals(
                    """
                  {
                  "message": "Fant ikke person",
                  "code": "fant_ikke_person"
                  }
                    """.trimIndent(),
                    bodyAsText(),
                    true,
                )
            }
        }
    }

    @Test
    fun `skal gi 403 når man ikke har tilgang til person`() {
        val clients =
            TestClientsBuilder(fixedClock, mock { on { utbetaling } doReturn mock() }).build(applicationConfig()).copy(
                personOppslag = object : PersonOppslag {
                    override fun person(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSystembrukerUtenCache(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun bostedsadresseMedMetadataForSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")
                    override fun personMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                        KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
                    override fun aktørIdMedSystembruker(fnr: Fnr, sakstype: Sakstype) = throw RuntimeException("Skal ikke kalles på")

                    override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) = KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
                    override fun borPåAdresse(
                        borPåAdresseRequest: BorPåAdresseRequest,
                        sakstype: Sakstype,
                    ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> = throw RuntimeException("Skal ikke kalles på")
                },
            )

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    clients = clients,
                )
            }
            defaultRequest(Post, "$PERSON_PATH/søk", listOf(Brukerrolle.Veileder)) {
                setBody(serialize(PersonSøkBody(fnr = Fnr.generer().toString(), sakstype = Sakstype.UFØRE.value)))
            }.apply {
                status shouldBe Forbidden
                JSONAssert.assertEquals(
                    """
                {
                  "message": "Ikke tilgang til å se person",
                  "code": "ikke_tilgang_til_person"
                }
                    """.trimIndent(),
                    bodyAsText(),
                    true,
                )
            }
        }
    }
}
