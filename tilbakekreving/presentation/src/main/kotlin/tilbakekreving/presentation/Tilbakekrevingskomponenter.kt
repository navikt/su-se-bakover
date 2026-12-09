package tilbakekreving.presentation

import dokument.domain.brev.BrevService
import dokument.domain.hendelser.DokumentHendelseRepo
import no.nav.su.se.bakover.common.auth.AzureAd
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig.ClientsConfig.SuProxyConfig
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkRepo
import no.nav.su.se.bakover.hendelse.domain.HendelseRepo
import no.nav.su.se.bakover.hendelse.domain.HendelsekonsumenterRepo
import no.nav.su.se.bakover.oppgave.domain.OppgaveHendelseRepo
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import person.domain.PersonService
import tilbakekreving.application.service.TilbakekrevingServices
import tilbakekreving.infrastructure.client.TilbakekrevingClients
import tilbakekreving.infrastructure.repo.TilbakekrevingRepos
import tilbakekreving.infrastructure.repo.kravgrunnlag.MapRåttKravgrunnlagTilHendelse
import tilgangstyring.application.TilgangstyringService
import java.time.Clock

/**
 * Et forsøk på modularisering av [no.nav.su.se.bakover.web.services.Services] og [no.nav.su.se.bakover.domain.DatabaseRepos] der de forskjellige modulene er ansvarlige for å wire opp sine komponenter.
 */
class Tilbakekrevingskomponenter(
    val repos: TilbakekrevingRepos,
    val services: TilbakekrevingServices,
    val clients: TilbakekrevingClients,
) {
    companion object {
        fun create(
            clock: Clock,
            sessionFactory: SessionFactory,
            hendelsekonsumenterRepo: HendelsekonsumenterRepo,
            sakService: SakService,
            oppgaveService: OppgaveService,
            oppgaveHendelseRepo: OppgaveHendelseRepo,
            mapRåttKravgrunnlagPåSakHendelse: MapRåttKravgrunnlagTilHendelse,
            hendelseRepo: HendelseRepo,
            dokumentHendelseRepo: DokumentHendelseRepo,
            brevService: BrevService,
            fritekstService: FritekstService,
            mottakerService: MottakerService,
            personService: PersonService,
            sakStatistikkRepo: SakStatistikkRepo,
            sakStatistikkService: SakStatistikkService,
            tilgangstyringService: TilgangstyringService,
            azureAd: AzureAd,
            suProxyConfig: SuProxyConfig,
        ): Tilbakekrevingskomponenter {
            val repos = TilbakekrevingRepos.create(
                clock = clock,
                sessionFactory = sessionFactory,
                hendelseRepo = hendelseRepo,
                hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                dokumentHendelseRepo = dokumentHendelseRepo,
            )
            val clients = TilbakekrevingClients.create(
                clock = clock,
                suProxyConfig = suProxyConfig,
                azureAd = azureAd,
            )
            return Tilbakekrevingskomponenter(
                repos = repos,
                services = TilbakekrevingServices.create(
                    clock = clock,
                    sessionFactory = sessionFactory,
                    kravgrunnlagRepo = repos.kravgrunnlagRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    sakService = sakService,
                    oppgaveService = oppgaveService,
                    tilbakekrevingsbehandlingRepo = repos.tilbakekrevingsbehandlingRepo,
                    oppgaveHendelseRepo = oppgaveHendelseRepo,
                    mapRåttKravgrunnlag = mapRåttKravgrunnlagPåSakHendelse,
                    dokumentHendelseRepo = dokumentHendelseRepo,
                    brevService = brevService,
                    fritekstService = fritekstService,
                    mottakerService = mottakerService,
                    personService = personService,
                    tilbakekrevingsklient = clients.tilbakekrevingsklient,
                    tilgangstyringService = tilgangstyringService,
                    sakStatistikkRepo = sakStatistikkRepo,
                    sakStatistikkService = sakStatistikkService,
                ),
                clients = clients,
            )
        }
    }
}
