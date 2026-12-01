package no.nav.su.se.bakover.test.tilbakekreving

import dokument.domain.brev.BrevService
import dokument.domain.hendelser.DokumentHendelseRepo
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
import tilbakekreving.presentation.Tilbakekrevingskomponenter
import tilgangstyring.application.TilgangstyringService
import java.time.Clock

/**
 * Database er ikke stubbet.
 */
fun tilbakekrevingskomponenterMedClientStubs(
    clock: Clock,
    sessionFactory: SessionFactory,
    hendelsekonsumenterRepo: HendelsekonsumenterRepo,
    sakService: SakService,
    oppgaveService: OppgaveService,
    oppgaveHendelseRepo: OppgaveHendelseRepo,
    mapRåttKravgrunnlagPåSakHendelse: MapRåttKravgrunnlagTilHendelse,
    hendelseRepo: HendelseRepo,
    sakStatistikkRepo: SakStatistikkRepo,
    sakStatistikkService: SakStatistikkService,
    dokumentHendelseRepo: DokumentHendelseRepo,
    brevService: BrevService,
    fritekstService: FritekstService,
    mottakerService: MottakerService,
    personService: PersonService,
    tilgangstyringService: TilgangstyringService,
): Tilbakekrevingskomponenter {
    val repos = TilbakekrevingRepos.create(
        clock = clock,
        sessionFactory = sessionFactory,
        hendelseRepo = hendelseRepo,
        hendelsekonsumenterRepo = hendelsekonsumenterRepo,
        dokumentHendelseRepo = dokumentHendelseRepo,
    )
    val clients = TilbakekrevingClients(
        tilbakekrevingsklient = TilbakekrevingsklientStub(
            clock = clock,
        ),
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
            tilbakekrevingsklient = clients.tilbakekrevingsklient,
            tilgangstyringService = tilgangstyringService,
            sakStatistikkRepo = sakStatistikkRepo,
            sakStatistikkService = sakStatistikkService,
            mottakerService = mottakerService,
            personService = personService,
        ),
        clients = clients,
    )
}
