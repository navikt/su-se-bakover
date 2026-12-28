package no.nav.su.se.bakover.web

import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.routing.Route
import io.ktor.server.routing.routing
import no.nav.su.se.bakover.client.Clients
import no.nav.su.se.bakover.common.infrastructure.audit.CefAuditLogger
import no.nav.su.se.bakover.common.infrastructure.brukerrolle.AzureGroupMapper
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.web.withUser
import no.nav.su.se.bakover.domain.DatabaseRepos
import no.nav.su.se.bakover.kontrollsamtale.infrastructure.web.kontrollsamtaleRoutes
import no.nav.su.se.bakover.service.dokument.DistribuerDokumentService
import no.nav.su.se.bakover.utenlandsopphold.application.annuller.AnnullerUtenlandsoppholdService
import no.nav.su.se.bakover.utenlandsopphold.application.korriger.KorrigerUtenlandsoppholdService
import no.nav.su.se.bakover.utenlandsopphold.application.registrer.RegistrerUtenlandsoppholdService
import no.nav.su.se.bakover.utenlandsopphold.infrastruture.web.utenlandsoppholdRoutes
import no.nav.su.se.bakover.web.external.frikortVedtakRoutes
import no.nav.su.se.bakover.web.routes.avstemming.avstemmingRoutes
import no.nav.su.se.bakover.web.routes.dokument.dokumentRoutes
import no.nav.su.se.bakover.web.routes.drift.driftRoutes
import no.nav.su.se.bakover.web.routes.drift.sakStatistikkRoutes
import no.nav.su.se.bakover.web.routes.drift.stønadstatistikkRoutes
import no.nav.su.se.bakover.web.routes.fritekst.fritekstRoutes
import no.nav.su.se.bakover.web.routes.grunnlag.eksterneFradrag.eksterneFradragRoutes
import no.nav.su.se.bakover.web.routes.historisk.historiskAlderRoutes
import no.nav.su.se.bakover.web.routes.historisk.historiskInfotrygdRevurderingRoutes
import no.nav.su.se.bakover.web.routes.klage.klageRoutes
import no.nav.su.se.bakover.web.routes.kontrollsamtale.kontrollsamtaleNotatRoute
import no.nav.su.se.bakover.web.routes.me.meRoutes
import no.nav.su.se.bakover.web.routes.mottaker.mottakerRoutes
import no.nav.su.se.bakover.web.routes.notat.notatRoutes
import no.nav.su.se.bakover.web.routes.nøkkeltall.nøkkeltallRoutes
import no.nav.su.se.bakover.web.routes.person.adresseOppslagRoutes
import no.nav.su.se.bakover.web.routes.person.personRoutes
import no.nav.su.se.bakover.web.routes.regulering.regulerTestRoute
import no.nav.su.se.bakover.web.routes.regulering.reguleringRoutes
import no.nav.su.se.bakover.web.routes.revurdering.revurderingRoutes
import no.nav.su.se.bakover.web.routes.sak.sakRoutes
import no.nav.su.se.bakover.web.routes.skatt.skattRoutes
import no.nav.su.se.bakover.web.routes.statistikk.statistikkVisningRoutes
import no.nav.su.se.bakover.web.routes.søknad.søknadRoutes
import no.nav.su.se.bakover.web.routes.søknadsbehandling.overordnetSøknadsbehandligRoutes
import no.nav.su.se.bakover.web.routes.tilbakekreving.tilbakekrevingRoutes
import no.nav.su.se.bakover.web.routes.vedtak.stønadsmottakereRoute
import no.nav.su.se.bakover.web.routes.vedtak.vedtakRoutes
import no.nav.su.se.bakover.web.routes.vilkår.opplysningsplikt.opplysningspliktRoutes
import no.nav.su.se.bakover.web.services.AccessCheckProxy
import no.nav.su.se.bakover.web.services.Services
import satser.domain.SatsFactory
import tilbakekreving.presentation.Tilbakekrevingskomponenter
import vilkår.formue.domain.FormuegrenserFactory
import økonomi.application.utbetaling.ResendUtbetalingService
import økonomi.presentation.api.økonomiRoutes
import java.time.Clock

internal fun Application.setupKtorRoutes(
    services: Services,
    clock: Clock,
    applicationConfig: ApplicationConfig,
    accessCheckProxy: AccessCheckProxy,
    extraRoutes: Route.(services: Services) -> Unit,
    azureGroupMapper: AzureGroupMapper,
    formuegrenserFactoryIDag: FormuegrenserFactory,
    satsFactoryIDag: SatsFactory,
    databaseRepos: DatabaseRepos,
    tilbakekrevingskomponenter: Tilbakekrevingskomponenter,
    clients: Clients,
    resendUtbetalingService: ResendUtbetalingService,
    distribuerDokumentService: DistribuerDokumentService,
) {
    routing {
        authenticate("frikort2") {
            frikortVedtakRoutes(services.vedtakService, clock)
        }

        authenticate("jwt") {
            withUser(applicationConfig) {
                meRoutes(applicationConfig, azureGroupMapper)
                withAccessProtectedServices(
                    accessCheckProxy,
                ) { accessProtectedServices ->
                    extraRoutes(this, services)
                    personRoutes(accessProtectedServices.person, clock)
                    adresseOppslagRoutes(
                        regoppslagService = accessProtectedServices.regoppslagService,
                    )
                    sakRoutes(accessProtectedServices.sak, clock, formuegrenserFactoryIDag)
                    historiskAlderRoutes(
                        supstonadHistoriskService = accessProtectedServices.supstonadHistoriskService,
                        personService = accessProtectedServices.person,
                        miljø = applicationConfig.runtimeEnvironment,
                    )
                    historiskInfotrygdRevurderingRoutes(
                        service = accessProtectedServices.historiskInfotrygdRevurderingService,
                        supstonadHistoriskService = accessProtectedServices.supstonadHistoriskService,
                        personService = accessProtectedServices.person,
                        miljø = applicationConfig.runtimeEnvironment,
                        iverksettelseAktiv = applicationConfig.runtimeEnvironment == ApplicationConfig.RuntimeEnvironment.Local ||
                            (
                                applicationConfig.runtimeEnvironment == ApplicationConfig.RuntimeEnvironment.Dev &&
                                    applicationConfig.oppdrag.utbetaling.historiskIverksettelseAktiv
                                ),
                    )
                    søknadRoutes(
                        søknadService = accessProtectedServices.søknad,
                        lukkSøknadService = accessProtectedServices.lukkSøknad,
                        avslåSøknadManglendeDokumentasjonService = accessProtectedServices.avslåSøknadManglendeDokumentasjonService,
                        clock = clock,
                        formuegrenserFactory = formuegrenserFactoryIDag,
                    )
                    overordnetSøknadsbehandligRoutes(
                        søknadsbehandlingServices = accessProtectedServices.søknadsbehandling,
                        clock = clock,
                        formuegrenserFactory = formuegrenserFactoryIDag,
                        satsFactory = satsFactoryIDag,
                    )
                    avstemmingRoutes(accessProtectedServices.avstemming, clock)
                    driftRoutes(
                        søknadService = accessProtectedServices.søknad,
                        ferdigstillVedtakService = accessProtectedServices.ferdigstillVedtak,
                        personhendelseService = accessProtectedServices.personhendelseService,
                        kontrollsamtaleDriftOversiktService = accessProtectedServices.kontrollsamtaleDriftOversiktService,
                        fradragsjobbenService = accessProtectedServices.fradragsjobbenService,
                        supstonadHistoriskService = accessProtectedServices.supstonadHistoriskService,
                        jobbKjøringRepo = databaseRepos.jobbKjøringRepo,
                        leaderPodLookup = clients.leaderPodLookup,
                    )
                    revurderingRoutes(
                        revurderingService = accessProtectedServices.revurdering,
                        sakService = accessProtectedServices.sak,
                        clock = clock,
                        formuegrenserFactory = formuegrenserFactoryIDag,
                        satsFactory = satsFactoryIDag,
                        stansAvYtelseService = accessProtectedServices.stansYtelse,
                        gjenopptakAvYtelseService = accessProtectedServices.gjenopptaYtelse,
                    )
                    klageRoutes(accessProtectedServices.klageService, clock)
                    dokumentRoutes(
                        brevService = accessProtectedServices.brev,
                        distribuerDokumentService = distribuerDokumentService,
                        journalpostAdresseService = accessProtectedServices.journalpostAdresseService,
                    )
                    nøkkeltallRoutes(accessProtectedServices.nøkkeltallService)
                    statistikkVisningRoutes(accessProtectedServices.statistikkVisningService)
                    stønadsmottakereRoute(accessProtectedServices.vedtakService, clock)
                    kontrollsamtaleRoutes(
                        kontrollsamtaleService = accessProtectedServices.kontrollsamtaleSetup.kontrollsamtaleService,
                        clock = clock,
                    )
                    kontrollsamtaleNotatRoute(
                        kontrollsamtaleNotatService = accessProtectedServices.kontrollsamtaleNotatService,
                        clock = clock,
                    )
                    reguleringRoutes(
                        accessProtectedServices.reguleringManuellService,
                        accessProtectedServices.reguleringGrunnbeløpAutomatiskService,
                        accessProtectedServices.reguleringStatusUteståendeService,
                        accessProtectedServices.omregningAldersFradragAutomatiskService,
                        accessProtectedServices.sakService,
                        formuegrenserFactoryIDag,
                        clock,
                        applicationConfig.runtimeEnvironment,
                    )
                    opplysningspliktRoutes(
                        søknadsbehandlingService = accessProtectedServices.søknadsbehandling.søknadsbehandlingService,
                        revurderingService = accessProtectedServices.revurdering,
                        formuegrenserFactory = formuegrenserFactoryIDag,
                        clock = clock,
                    )
                    skattRoutes(accessProtectedServices.skatteService)
                    eksterneFradragRoutes(
                        services.sak,
                        clients.aapApiInternClient,
                        clients.pesysklient,
                        services.person,
                        clock = clock,
                    )
                    utenlandsoppholdRoutes(
                        registerService = RegistrerUtenlandsoppholdService(
                            sakRepo = databaseRepos.sak,
                            utenlandsoppholdRepo = databaseRepos.utenlandsoppholdRepo,
                            queryJournalpostClient = clients.queryJournalpostClient,
                            auditLogger = CefAuditLogger,
                            personService = services.person,
                        ),
                        korrigerService = KorrigerUtenlandsoppholdService(
                            sakRepo = databaseRepos.sak,
                            utenlandsoppholdRepo = databaseRepos.utenlandsoppholdRepo,
                            queryJournalpostClient = clients.queryJournalpostClient,
                            auditLogger = CefAuditLogger,
                            personService = services.person,
                        ),
                        annullerService = AnnullerUtenlandsoppholdService(
                            sakRepo = databaseRepos.sak,
                            utenlandsoppholdRepo = databaseRepos.utenlandsoppholdRepo,
                            auditLogger = CefAuditLogger,
                            personService = services.person,
                        ),
                    )
                    tilbakekrevingRoutes(
                        opprettTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.opprettTilbakekrevingsbehandlingService,
                        månedsvurderingerTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.månedsvurderingerTilbakekrevingsbehandlingService,
                        brevTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.brevTilbakekrevingsbehandlingService,
                        forhåndsvisVedtaksbrevTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.forhåndsvisVedtaksbrevTilbakekrevingsbehandlingService,
                        forhåndsvarsleTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.forhåndsvarsleTilbakekrevingsbehandlingService,
                        forhåndsvisForhåndsvarselTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.forhåndsvisForhåndsvarselTilbakekrevingsbehandlingService,
                        tilbakekrevingsbehandlingTilAttesteringService = tilbakekrevingskomponenter.services.tilbakekrevingsbehandlingTilAttesteringService,
                        visUtsendtForhåndsvarselbrevForTilbakekrevingService = tilbakekrevingskomponenter.services.visUtsendtForhåndsvarselbrevForTilbakekrevingService,
                        underkjennTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.underkjennTilbakekrevingsbehandlingService,
                        iverksettTilbakekrevingService = tilbakekrevingskomponenter.services.iverksettTilbakekrevingService,
                        avbrytTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.avbrytTilbakekrevingsbehandlingService,
                        oppdaterKravgrunnlagService = tilbakekrevingskomponenter.services.oppdaterKravgrunnlagService,
                        notatTilbakekrevingsbehandlingService = tilbakekrevingskomponenter.services.notatTilbakekrevingsbehandlingService,
                        annullerKravgrunnlagService = tilbakekrevingskomponenter.services.annullerKravgrunnlagService,
                    )
                    økonomiRoutes(resendUtbetalingService)
                    vedtakRoutes(accessProtectedServices.vedtakService, formuegrenserFactoryIDag)
                    fritekstRoutes(accessProtectedServices.fritekstService)
                    sakStatistikkRoutes(accessProtectedServices.sakstatistikkBigQueryService)
                    stønadstatistikkRoutes(services.stønadStatistikkJobService)
                    mottakerRoutes(accessProtectedServices.mottakerService)
                    notatRoutes(accessProtectedServices.notatService, clock)

                    // Test
                    regulerTestRoute(databaseRepos.reguleringKjøringRepo, applicationConfig.runtimeEnvironment)
                }
            }
        }
    }
}

private fun Route.withAccessProtectedServices(
    accessCheckProxy: AccessCheckProxy,
    build: Route.(services: Services) -> Unit,
) = build(accessCheckProxy.proxy())
