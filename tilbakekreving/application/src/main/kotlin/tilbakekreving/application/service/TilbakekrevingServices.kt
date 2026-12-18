package tilbakekreving.application.service

import dokument.domain.brev.BrevService
import dokument.domain.hendelser.DokumentHendelseRepo
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkRepo
import no.nav.su.se.bakover.hendelse.domain.HendelsekonsumenterRepo
import no.nav.su.se.bakover.oppgave.domain.OppgaveHendelseRepo
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import person.domain.PersonService
import tilbakekreving.application.service.avbrutt.AvbrytTilbakekrevingsbehandlingService
import tilbakekreving.application.service.consumer.GenererDokumentForForhåndsvarselTilbakekrevingKonsument
import tilbakekreving.application.service.consumer.GenererVedtaksbrevTilbakekrevingKonsument
import tilbakekreving.application.service.consumer.KnyttKravgrunnlagTilSakOgUtbetalingKonsument
import tilbakekreving.application.service.consumer.LukkOppgaveForTilbakekrevingshendelserKonsument
import tilbakekreving.application.service.consumer.OppdaterOppgaveForTilbakekrevingshendelserKonsument
import tilbakekreving.application.service.consumer.OpprettOppgaveForTilbakekrevingshendelserKonsument
import tilbakekreving.application.service.forhåndsvarsel.ForhåndsvarsleTilbakekrevingsbehandlingService
import tilbakekreving.application.service.forhåndsvarsel.ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingService
import tilbakekreving.application.service.forhåndsvarsel.VisUtsendtForhåndsvarselbrevForTilbakekrevingService
import tilbakekreving.application.service.iverksett.IverksettTilbakekrevingService
import tilbakekreving.application.service.kravgrunnlag.AnnullerKravgrunnlagService
import tilbakekreving.application.service.kravgrunnlag.OppdaterKravgrunnlagService
import tilbakekreving.application.service.kravgrunnlag.RåttKravgrunnlagService
import tilbakekreving.application.service.notat.NotatTilbakekrevingsbehandlingService
import tilbakekreving.application.service.opprett.OpprettTilbakekrevingsbehandlingService
import tilbakekreving.application.service.tilAttestering.TilbakekrevingsbehandlingTilAttesteringService
import tilbakekreving.application.service.underkjenn.UnderkjennTilbakekrevingsbehandlingService
import tilbakekreving.application.service.vurder.BrevTilbakekrevingsbehandlingService
import tilbakekreving.application.service.vurder.ForhåndsvisVedtaksbrevTilbakekrevingsbehandlingService
import tilbakekreving.application.service.vurder.MånedsvurderingerTilbakekrevingsbehandlingService
import tilbakekreving.domain.TilbakekrevingsbehandlingRepo
import tilbakekreving.domain.kravgrunnlag.repo.KravgrunnlagRepo
import tilbakekreving.domain.vedtak.Tilbakekrevingsklient
import tilbakekreving.infrastructure.repo.kravgrunnlag.MapRåttKravgrunnlagTilHendelse
import tilgangstyring.application.TilgangstyringService
import java.time.Clock

/**
 * Et forsøk på modularisering av [no.nav.su.se.bakover.web.services.Services] der de forskjellige modulene er ansvarlige for å wire opp sine komponenter.
 *
 * Det kan hende vi må splitte denne i en data class + builder.
 */
class TilbakekrevingServices(
    val brevTilbakekrevingsbehandlingService: BrevTilbakekrevingsbehandlingService,
    val forhåndsvisVedtaksbrevTilbakekrevingsbehandlingService: ForhåndsvisVedtaksbrevTilbakekrevingsbehandlingService,
    val knyttKravgrunnlagTilSakOgUtbetalingKonsument: KnyttKravgrunnlagTilSakOgUtbetalingKonsument,
    val månedsvurderingerTilbakekrevingsbehandlingService: MånedsvurderingerTilbakekrevingsbehandlingService,
    val opprettTilbakekrevingsbehandlingService: OpprettTilbakekrevingsbehandlingService,
    val råttKravgrunnlagService: RåttKravgrunnlagService,
    val forhåndsvarsleTilbakekrevingsbehandlingService: ForhåndsvarsleTilbakekrevingsbehandlingService,
    val forhåndsvisForhåndsvarselTilbakekrevingsbehandlingService: ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingService,
    val genererDokumentForForhåndsvarselTilbakekrevingKonsument: GenererDokumentForForhåndsvarselTilbakekrevingKonsument,
    val opprettOppgaveForTilbakekrevingshendelserKonsument: OpprettOppgaveForTilbakekrevingshendelserKonsument,
    val tilbakekrevingsbehandlingTilAttesteringService: TilbakekrevingsbehandlingTilAttesteringService,
    val visUtsendtForhåndsvarselbrevForTilbakekrevingService: VisUtsendtForhåndsvarselbrevForTilbakekrevingService,
    val underkjennTilbakekrevingsbehandlingService: UnderkjennTilbakekrevingsbehandlingService,
    val iverksettTilbakekrevingService: IverksettTilbakekrevingService,
    val avbrytTilbakekrevingsbehandlingService: AvbrytTilbakekrevingsbehandlingService,
    val lukkOppgaveForTilbakekrevingshendelserKonsument: LukkOppgaveForTilbakekrevingshendelserKonsument,
    val oppdaterOppgaveForTilbakekrevingshendelserKonsument: OppdaterOppgaveForTilbakekrevingshendelserKonsument,
    val oppdaterKravgrunnlagService: OppdaterKravgrunnlagService,
    val notatTilbakekrevingsbehandlingService: NotatTilbakekrevingsbehandlingService,
    val vedtaksbrevTilbakekrevingKonsument: GenererVedtaksbrevTilbakekrevingKonsument,
    val annullerKravgrunnlagService: AnnullerKravgrunnlagService,
) {
    companion object {
        fun create(
            clock: Clock,
            sessionFactory: SessionFactory,
            kravgrunnlagRepo: KravgrunnlagRepo,
            hendelsekonsumenterRepo: HendelsekonsumenterRepo,
            sakService: SakService,
            oppgaveService: OppgaveService,
            tilbakekrevingsbehandlingRepo: TilbakekrevingsbehandlingRepo,
            oppgaveHendelseRepo: OppgaveHendelseRepo,
            mapRåttKravgrunnlag: MapRåttKravgrunnlagTilHendelse,
            dokumentHendelseRepo: DokumentHendelseRepo,
            brevService: BrevService,
            mottakerService: MottakerService,
            personService: PersonService,
            fritekstService: FritekstService,
            tilbakekrevingsklient: Tilbakekrevingsklient,
            tilgangstyringService: TilgangstyringService,
            sakStatistikkRepo: SakStatistikkRepo,
            sakStatistikkService: SakStatistikkService,
        ): TilbakekrevingServices {
            return TilbakekrevingServices(
                brevTilbakekrevingsbehandlingService = BrevTilbakekrevingsbehandlingService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    clock = clock,
                    fritekstService = fritekstService,
                ),
                forhåndsvisVedtaksbrevTilbakekrevingsbehandlingService = ForhåndsvisVedtaksbrevTilbakekrevingsbehandlingService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    brevService = brevService,
                    fritekstService = fritekstService,
                    mottakerService = mottakerService,
                ),
                knyttKravgrunnlagTilSakOgUtbetalingKonsument = KnyttKravgrunnlagTilSakOgUtbetalingKonsument(
                    kravgrunnlagRepo = kravgrunnlagRepo,
                    sakService = sakService,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    mapRåttKravgrunnlag = mapRåttKravgrunnlag,
                    clock = clock,
                    sessionFactory = sessionFactory,
                ),
                månedsvurderingerTilbakekrevingsbehandlingService = MånedsvurderingerTilbakekrevingsbehandlingService(
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    sakService = sakService,
                    tilgangstyring = tilgangstyringService,
                    clock = clock,
                ),
                opprettTilbakekrevingsbehandlingService = OpprettTilbakekrevingsbehandlingService(
                    sessionFactory = sessionFactory,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    tilgangstyring = tilgangstyringService,
                    clock = clock,
                    sakService = sakService,
                    sakStatistikkService = sakStatistikkService,
                ),
                råttKravgrunnlagService = RåttKravgrunnlagService(
                    kravgrunnlagRepo = kravgrunnlagRepo,
                    clock = clock,
                ),
                forhåndsvarsleTilbakekrevingsbehandlingService = ForhåndsvarsleTilbakekrevingsbehandlingService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    mottakerService = mottakerService,
                    fritekstService = fritekstService,
                    clock = clock,
                ),
                forhåndsvisForhåndsvarselTilbakekrevingsbehandlingService = ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    brevService = brevService,
                ),
                genererDokumentForForhåndsvarselTilbakekrevingKonsument = GenererDokumentForForhåndsvarselTilbakekrevingKonsument(
                    sakService = sakService,
                    brevService = brevService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    dokumentHendelseRepo = dokumentHendelseRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    mottakerService = mottakerService,
                    sessionFactory = sessionFactory,
                    clock = clock,
                ),
                opprettOppgaveForTilbakekrevingshendelserKonsument = OpprettOppgaveForTilbakekrevingshendelserKonsument(
                    sakService = sakService,
                    oppgaveService = oppgaveService,
                    tilbakekrevingsbehandlingHendelseRepo = tilbakekrevingsbehandlingRepo,
                    oppgaveHendelseRepo = oppgaveHendelseRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    sessionFactory = sessionFactory,
                    clock = clock,
                ),
                tilbakekrevingsbehandlingTilAttesteringService = TilbakekrevingsbehandlingTilAttesteringService(
                    sessionFactory = sessionFactory,
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    clock = clock,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    sakStatistikkService = sakStatistikkService,
                ),
                visUtsendtForhåndsvarselbrevForTilbakekrevingService = VisUtsendtForhåndsvarselbrevForTilbakekrevingService(
                    dokumentHendelseRepo = dokumentHendelseRepo,
                    tilgangstyring = tilgangstyringService,
                ),
                underkjennTilbakekrevingsbehandlingService = UnderkjennTilbakekrevingsbehandlingService(
                    sessionFactory = sessionFactory,
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    clock = clock,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    sakStatistikkService = sakStatistikkService,
                ),

                iverksettTilbakekrevingService = IverksettTilbakekrevingService(
                    sessionFactory = sessionFactory,
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    clock = clock,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    tilbakekrevingsklient = tilbakekrevingsklient,
                    sakStatistikkService = sakStatistikkService,
                    mottakerService = mottakerService,
                    personService = personService,
                ),
                avbrytTilbakekrevingsbehandlingService = AvbrytTilbakekrevingsbehandlingService(
                    sessionFactory = sessionFactory,
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    clock = clock,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    sakStatistikkService = sakStatistikkService,
                ),
                lukkOppgaveForTilbakekrevingshendelserKonsument = LukkOppgaveForTilbakekrevingshendelserKonsument(
                    sakService = sakService,
                    oppgaveService = oppgaveService,
                    tilbakekrevingsbehandlingHendelseRepo = tilbakekrevingsbehandlingRepo,
                    oppgaveHendelseRepo = oppgaveHendelseRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    sessionFactory = sessionFactory,
                    clock = clock,
                ),
                oppdaterOppgaveForTilbakekrevingshendelserKonsument = OppdaterOppgaveForTilbakekrevingshendelserKonsument(
                    sakService = sakService,
                    oppgaveService = oppgaveService,
                    tilbakekrevingsbehandlingHendelseRepo = tilbakekrevingsbehandlingRepo,
                    oppgaveHendelseRepo = oppgaveHendelseRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    sessionFactory = sessionFactory,
                    clock = clock,
                ),
                oppdaterKravgrunnlagService = OppdaterKravgrunnlagService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    clock = clock,
                ),
                notatTilbakekrevingsbehandlingService = NotatTilbakekrevingsbehandlingService(
                    tilgangstyring = tilgangstyringService,
                    sakService = sakService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    clock = clock,
                ),
                vedtaksbrevTilbakekrevingKonsument = GenererVedtaksbrevTilbakekrevingKonsument(
                    sakService = sakService,
                    brevService = brevService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    dokumentHendelseRepo = dokumentHendelseRepo,
                    hendelsekonsumenterRepo = hendelsekonsumenterRepo,
                    sessionFactory = sessionFactory,
                    clock = clock,
                    fritekstService = fritekstService,
                    mottakerService = mottakerService,
                ),
                annullerKravgrunnlagService = AnnullerKravgrunnlagService(
                    tilgangstyring = tilgangstyringService,
                    tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                    sakService = sakService,
                    kravgrunnlagRepo = kravgrunnlagRepo,
                    tilbakekrevingsklient = tilbakekrevingsklient,
                    sessionFactory = sessionFactory,
                    sakStatistikkService = sakStatistikkService,
                    clock = clock,
                ),
            )
        }
    }
}
