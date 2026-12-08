package no.nav.su.se.bakover.test.application

import beregning.domain.BeregningStrategyFactory
import dokument.domain.brev.BrevService
import dokument.domain.hendelser.DokumentHendelseRepo
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.headers
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.server.application.Application
import io.ktor.server.routing.Route
import io.ktor.util.AttributeKey
import kotlinx.coroutines.runBlocking
import no.nav.su.se.bakover.client.Clients
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.jms.JmsConfig
import no.nav.su.se.bakover.common.infrastructure.persistence.DbMetrics
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.dokument.infrastructure.Dokumentkomponenter
import no.nav.su.se.bakover.domain.DatabaseRepos
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkRepo
import no.nav.su.se.bakover.hendelse.domain.HendelseRepo
import no.nav.su.se.bakover.hendelse.domain.HendelsekonsumenterRepo
import no.nav.su.se.bakover.oppgave.domain.OppgaveHendelseRepo
import no.nav.su.se.bakover.service.dokument.DistribuerDokumentService
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import no.nav.su.se.bakover.test.applicationConfig
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.jwt.DEFAULT_IDENT
import no.nav.su.se.bakover.test.jwt.asBearerToken
import no.nav.su.se.bakover.test.jwt.jwtStub
import no.nav.su.se.bakover.web.services.AccessCheckProxy
import no.nav.su.se.bakover.web.services.Services
import no.nav.su.se.bakover.web.susebakover
import org.mockito.kotlin.mock
import person.domain.PersonService
import satser.domain.SatsFactory
import satser.domain.supplerendestønad.SatsFactoryForSupplerendeStønad
import tilbakekreving.infrastructure.repo.kravgrunnlag.MapRåttKravgrunnlagTilHendelse
import tilbakekreving.presentation.Tilbakekrevingskomponenter
import tilgangstyring.application.TilgangstyringService
import vilkår.formue.domain.FormuegrenserFactory
import økonomi.application.utbetaling.ResendUtbetalingService
import java.time.Clock

/**
 * Contains setup-code for web-server-tests (routes).
 * Defaultly mocks everything except what is required to run the routes.
 */
fun Application.runApplicationWithMocks(
    clock: Clock = fixedClock,
    dbMetrics: DbMetrics = mock(),
    applicationConfig: ApplicationConfig = applicationConfig(),
    satsFactory: SatsFactoryForSupplerendeStønad = mock(),
    satsFactoryIDag: SatsFactory = mock(),
    formuegrenserFactoryIDag: FormuegrenserFactory = mock(),
    defaultSakstype: Sakstype = Sakstype.UFØRE,
    defaultFnr: List<Fnr> = emptyList(),
    databaseRepos: DatabaseRepos = mockedDatabaseRepos(defaultSakstype, defaultFnr),
    jmsConfig: JmsConfig = mock(),
    clients: Clients = mockedClients(),
    sakStatistikkService: SakStatistikkService = mock(),
    services: Services = mockedServices(),
    tilbakekrevingskomponenter: (
        clock: Clock,
        sessionFactory: SessionFactory,
        hendelsekonsumenterRepo: HendelsekonsumenterRepo,
        sakService: SakService,
        oppgaveService: OppgaveService,
        oppgaveHendelseRepo: OppgaveHendelseRepo,
        mapRåttKravgrunnlag: MapRåttKravgrunnlagTilHendelse,
        hendelseRepo: HendelseRepo,
        sakStatistikkRepo: SakStatistikkRepo,
        sakStatistikkService: SakStatistikkService,
        dokumentHendelseRepo: DokumentHendelseRepo,
        brevService: BrevService,
        fritekstService: FritekstService,
        mottakerService: MottakerService,
        personService: PersonService,
        tilgangstyringService: TilgangstyringService,
    ) -> Tilbakekrevingskomponenter = { clockFunParam, sessionFactory, hendelsekonsumenterRepo, sak, oppgave, oppgaveHendelseRepo, mapRåttKravgrunnlagPåSakHendelse, hendelseRepo, sakStatistikkRepo, sakStatistikkService, dokumentHendelseRepo, brevService, fritekstService, mottakerService, personService, tilgangstyringService ->
        Tilbakekrevingskomponenter.create(
            clock = clockFunParam,
            sessionFactory = sessionFactory,
            hendelsekonsumenterRepo = hendelsekonsumenterRepo,
            sakService = sak,
            oppgaveService = oppgave,
            oppgaveHendelseRepo = oppgaveHendelseRepo,
            mapRåttKravgrunnlagPåSakHendelse = mapRåttKravgrunnlagPåSakHendelse,
            hendelseRepo = hendelseRepo,
            dokumentHendelseRepo = dokumentHendelseRepo,
            brevService = brevService,
            fritekstService = fritekstService,
            mottakerService = mottakerService,
            personService = personService,
            tilgangstyringService = tilgangstyringService,
            sakStatistikkRepo = sakStatistikkRepo,
            sakStatistikkService = sakStatistikkService,
            azureAd = clients.azureAd,
            suProxyConfig = applicationConfig.clientsConfig.suProxyConfig,
        )
    },
    dokumentkomponenter: Dokumentkomponenter = mock(),
    accessCheckProxy: AccessCheckProxy = AccessCheckProxy(
        personRepo = databaseRepos.person,
        services = services,
        tilbakekrevingsbehandlingRepo = databaseRepos.tilbakekrevingsbehandlingRepo,
    ),
    beregningStrategyFactory: BeregningStrategyFactory = mock(),
    resendUtbetalingService: ResendUtbetalingService = mock(),
    distribuerDokumentService: DistribuerDokumentService = mock(),
    extraRoutes: Route.(services: Services) -> Unit = {},
) {
    return susebakover(
        clock = clock,
        dbMetrics = dbMetrics,
        applicationConfig = applicationConfig,
        satsFactory = satsFactory,
        satsFactoryIDag = satsFactoryIDag,
        formuegrenserFactoryIDag = formuegrenserFactoryIDag,
        databaseRepos = databaseRepos,
        jmsConfig = jmsConfig,
        clients = clients,
        sakStatistikkService = sakStatistikkService,
        services = services,
        tilbakekrevingskomponenter = tilbakekrevingskomponenter,
        dokumentkomponenter = dokumentkomponenter,
        accessCheckProxy = accessCheckProxy,
        beregningStrategyFactory = beregningStrategyFactory,
        resendUtbetalingService = resendUtbetalingService,
        distribuerDokumentService = distribuerDokumentService,
        extraRoutes = extraRoutes,
        disableConsumersAndJobs = true,

    )
}

private const val DEFAULT_CALL_ID = "her skulle vi sikkert hatt en korrelasjonsid"

/**
 * Henter tokens til [defaultRequest].
 */
interface TokenKilde {
    suspend fun hentToken(navIdent: String): String
}

/**
 * Settes på en [HttpClient] som kaller en app som ikke godtar stub-tokens, f.eks. den lokale appen fra dev-rutene.
 * Uten en tokenkilde bruker [defaultRequest] stub-tokens fra [jwtStub], som bare godtas når appen kjører med
 * [ApplicationConfig.RuntimeEnvironment.Test].
 *
 * Med en tokenkilde avgjør utstederen roller og eksterne roller; `roller` og `externalRoles` i [defaultRequest] brukes
 * da ikke.
 */
val tokenKildeKey = AttributeKey<TokenKilde>("TokenKilde")

fun defaultRequest(
    method: HttpMethod,
    uri: String,
    roller: List<Brukerrolle> = emptyList(),
    navIdent: String = DEFAULT_IDENT,
    correlationId: String = DEFAULT_CALL_ID,
    client: HttpClient,
    body: String? = null,
    externalRoles: List<String>? = null,
    setup: HttpRequestBuilder.() -> Unit = {},
): HttpResponse {
    return runBlocking {
        val token = client.attributes.getOrNull(tokenKildeKey)?.hentToken(navIdent)
            ?: jwtStub.createJwtToken(roller = roller, navIdent = navIdent, externalRoles = externalRoles)
        val bearerToken = token.asBearerToken()
        client.request(uri) {
            this.method = method
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            this.headers {
                append(HttpHeaders.XCorrelationId, correlationId)
                append(HttpHeaders.Authorization, bearerToken)
            }
            setup()
        }
    }
}
