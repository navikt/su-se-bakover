package no.nav.su.se.bakover.web.routes.historisk

import arrow.core.left
import arrow.core.right
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.common.audit.AuditLogEvent
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdSimulering
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.test.historisk.HistoriskInfotrygdOppdragTestdata
import no.nav.su.se.bakover.web.TestServicesBuilder
import no.nav.su.se.bakover.web.defaultRequest
import no.nav.su.se.bakover.web.testSusebakoverWithMockedDb
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.slf4j.LoggerFactory
import person.domain.KunneIkkeHentePerson
import person.domain.PersonService
import java.math.BigDecimal

@Isolated
internal class HistoriskSimuleringRoutesTest {
    private val data = HistoriskInfotrygdOppdragTestdata
    private val fnr = Fnr("12345678910")
    private val beregnet = data.revurdering()
    private val sakInfo = SakInfo(beregnet.sakId, Saksnummer(2021L), fnr, Sakstype.ALDER)
    private val path = "$HISTORISK_ALDERSSAK_PATH/revurderinger/${beregnet.id.value}/simuler"
    private val auditLogger = "auditLogger"
    private val oppdragsrespons = data.simuleringsrespons(fnr)
    private val simulert = simuler(beregnet, data.gammeltBeløp)

    @Test
    fun `saksbehandler kan simulere med persontilgang og audit`() {
        val service = service()
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn Unit.right()
        }
        val logger = LoggerFactory.getLogger(auditLogger) as Logger
        val applikasjonslogger = LoggerFactory.getLogger("io.ktor.test") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        applikasjonslogger.addAppender(appender)
        try {
            testApplication {
                application {
                    testSusebakoverWithMockedDb(
                        services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                    )
                }
                val response = defaultRequest(
                    method = HttpMethod.Post,
                    uri = path,
                    roller = listOf(Brukerrolle.Saksbehandler),
                    navIdent = data.saksbehandler.navIdent,
                )
                val body = response.bodyAsText()
                val serverfeil = appender.list.mapNotNull { event ->
                    event.throwableProxy?.let { "${it.className}: ${it.message?.take(400)}" }
                }
                withClue("POST $path svarte ${response.status}. Respons: ${body.take(1_000)}. Serverfeil: $serverfeil") {
                    response.status shouldBe HttpStatusCode.OK
                }
                deserialize<HistoriskInfotrygdRevurderingResponse>(body) shouldBe simulert.toResponse()
                body shouldNotContain "råRespons"
                body shouldNotContain requireNotNull(simulert.simulering).respons.råRespons
            }
            val audit = appender.list.single { it.formattedMessage.contains("flexString2=${beregnet.id.value}") }
            audit.formattedMessage shouldContain AuditLogEvent.Action.UPDATE.value
            audit.formattedMessage shouldContain "duid=$fnr"
            verify(personService).sjekkTilgangTilPerson(fnr, Sakstype.ALDER)
            verify(service).simuler(beregnet.id, data.saksbehandler)
        } finally {
            logger.detachAppender(appender)
            applikasjonslogger.detachAppender(appender)
            appender.stop()
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `simulering og gjenåpning viser beregnede beløp uavhengig av posteringene`(opphør: Boolean) {
        val gammeltBeløp = BigDecimal(3423)
        val redusertBeløp = BigDecimal(1604)
        val beregnet = data.revurdering(beregning = data.beregning(opphør = opphør, beløp = redusertBeløp))
        val simulert = simuler(beregnet, gammeltBeløp)
        val behandlingPath = "$HISTORISK_ALDERSSAK_PATH/revurderinger/${beregnet.id.value}"
        val service = mock<HistoriskInfotrygdRevurderingService> {
            on { simuler(beregnet.id, data.saksbehandler) } doReturn simulert.right()
        }
        whenever(service.hentMedSakInfo(beregnet.id)).thenReturn(sakInfo to beregnet, sakInfo to simulert)
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn Unit.right()
        }
        val nyttBeløp = if (opphør) BigDecimal.ZERO else redusertBeløp
        val differanse = if (opphør) -gammeltBeløp else BigDecimal(-1819)

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                )
            }
            val forespørsler = listOf(HttpMethod.Post to "$behandlingPath/simuler", HttpMethod.Get to behandlingPath)
            forespørsler.forEach { (metode, uri) ->
                val response = defaultRequest(
                    method = metode,
                    uri = uri,
                    roller = listOf(Brukerrolle.Saksbehandler),
                    navIdent = data.saksbehandler.navIdent,
                )
                response.status shouldBe HttpStatusCode.OK
                val behandling = deserialize<HistoriskInfotrygdRevurderingResponse>(response.bodyAsText())
                val simulering = requireNotNull(behandling.simulering)
                simulering.resultat shouldBe oppdragsrespons.beregning
                simulering.beregnedeMånedsbeløp.map { it.måned } shouldBe beregnet.periode.måneder().map { it.toString() }
                simulering.beregnedeMånedsbeløp.forEach {
                    it.gammeltBeløp.compareTo(gammeltBeløp) shouldBe 0
                    it.nyttBeløp.compareTo(nyttBeløp) shouldBe 0
                    it.differanse.compareTo(differanse) shouldBe 0
                }
            }
        }
    }

    @Test
    fun `manglende rolle avvises før behandling og person hentes`() {
        val service = service()
        val personService = mock<PersonService>()
        Brukerrolle.entries.filterNot { it == Brukerrolle.Saksbehandler }.forEach { rolle ->
            testApplication {
                application {
                    testSusebakoverWithMockedDb(
                        services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                    )
                }
                defaultRequest(HttpMethod.Post, path, listOf(rolle)).status shouldBe
                    HttpStatusCode.Forbidden
            }
        }
        verifyNoInteractions(service, personService)
    }

    @Test
    fun `manglende token gir ikke tilgang til simulering`() {
        val service = service()
        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(historiskInfotrygdRevurderingService = service),
                )
            }
            client.post(path).status shouldBe HttpStatusCode.Unauthorized
        }
        verifyNoInteractions(service)
    }

    @Test
    fun `manglende persontilgang stopper simulering og auditerer oppslaget`() {
        val service = service()
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
        }
        val logger = LoggerFactory.getLogger(auditLogger) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            testApplication {
                application {
                    testSusebakoverWithMockedDb(
                        services = TestServicesBuilder.services(person = personService, historiskInfotrygdRevurderingService = service),
                    )
                }
                defaultRequest(HttpMethod.Post, path, listOf(Brukerrolle.Saksbehandler)).status shouldBe
                    HttpStatusCode.Forbidden
            }
            appender.list.single { it.formattedMessage.contains("flexString2=${beregnet.id.value}") }
                .formattedMessage shouldContain AuditLogEvent.Action.SEARCH.value
            verify(service, never()).simuler(any(), any())
        } finally {
            logger.detachAppender(appender)
            appender.stop()
        }
    }

    private fun service(): HistoriskInfotrygdRevurderingService = mock {
        on { hentMedSakInfo(beregnet.id) } doReturn (sakInfo to beregnet)
        on { simuler(beregnet.id, data.saksbehandler) } doReturn simulert.right()
    }

    private fun simuler(beregnet: HistoriskInfotrygdRevurdering, gammeltBeløp: BigDecimal) =
        beregnet.simuler(
            HistoriskInfotrygdSimulering(
                grunnlag = requireNotNull(beregnet.beregning),
                simuleringsperiode = beregnet.periode,
                simulert = data.tidspunkt,
                harEksisterendeSuOppdrag = false,
                respons = oppdragsrespons,
                tidligereVedtaksbeløp = beregnet.periode.måneder().associateWith { gammeltBeløp },
            ),
            data.saksbehandler,
            data.tidspunkt,
        ).fold({ error(it.toString()) }, { it })
}
