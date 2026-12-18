package tilbakekreving.application.service.tilAttestering

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import org.slf4j.LoggerFactory
import tilbakekreving.domain.TilbakekrevingsbehandlingRepo
import tilbakekreving.domain.TilbakekrevingsbehandlingTilAttestering
import tilbakekreving.domain.UnderBehandling
import tilbakekreving.domain.tilAttestering
import tilbakekreving.domain.tilAttestering.KunneIkkeSendeTilAttestering
import tilbakekreving.domain.tilAttestering.TilbakekrevingsbehandlingTilAttesteringCommand
import tilgangstyring.application.TilgangstyringService
import java.time.Clock

class TilbakekrevingsbehandlingTilAttesteringService(
    private val sessionFactory: SessionFactory,
    private val tilgangstyring: TilgangstyringService,
    private val sakService: SakService,
    private val clock: Clock,
    private val tilbakekrevingsbehandlingRepo: TilbakekrevingsbehandlingRepo,
    private val sakStatistikkService: SakStatistikkService,
) {
    private val log = LoggerFactory.getLogger(this::class.java)

    fun tilAttestering(
        command: TilbakekrevingsbehandlingTilAttesteringCommand,
    ): Either<KunneIkkeSendeTilAttestering, TilbakekrevingsbehandlingTilAttestering> {
        tilgangstyring.assertHarTilgangTilSak(command.sakId).onLeft {
            return KunneIkkeSendeTilAttestering.IkkeTilgang(it).left()
        }
        val id = command.tilbakekrevingsbehandlingId

        val sak = sakService.hentSak(command.sakId).getOrElse {
            throw IllegalStateException("Kunne ikke sende tilbakekrevingsbehandling $id til attestering, fant ikke sak ${command.sakId}")
        }
        if (sak.versjon != command.klientensSisteSaksversjon) {
            log.info("Tilbakekreving til attestering - Sakens versjon (${sak.versjon}) er ulik saksbehandlers versjon. Command: $command")
            return KunneIkkeSendeTilAttestering.UlikVersjon.left()
        }
        val behandling = (
            sak.behandlinger.tilbakekrevinger.hent(id)
                ?: throw IllegalStateException("Kunne ikke sende tilbakekrevingsbehandling $id til attestering, fant ikke tilbakekrevingsbehandling på sak ${command.sakId}")
            ).let {
            it as? UnderBehandling.MedKravgrunnlag.Utfylt
                ?: throw IllegalStateException("Kunne ikke sende tilbakekrevingsbehandling $id til attestering, behandlingen er ikke i tilstanden utfylt")
        }

        if (sak.uteståendeKravgrunnlag != behandling.kravgrunnlag) {
            log.info("Kunne ikke sende tilbakekrevingsbehandling $id til attestering, kravgrunnlaget på behandlingen (eksternKravgrunnlagId ${behandling.kravgrunnlag.eksternKravgrunnlagId}) er ikke det samme som det som er på saken (eksternKravgrunnlagId ${sak.uteståendeKravgrunnlag?.eksternKravgrunnlagId}). For sakId ${sak.id}")
            return KunneIkkeSendeTilAttestering.KravgrunnlagetHarEndretSeg.left()
        }

        val kode6Vurdering = sakStatistikkService.vurderKode6ForTilbakekreving(sak, behandling.kravgrunnlag)

        return behandling.tilAttestering(
            nesteVersjon = sak.versjon.inc(),
            clock = clock,
            utførtAv = command.utførtAv,
        ).let { hendelse ->
            sessionFactory.withTransactionContext { tx ->
                tilbakekrevingsbehandlingRepo.lagre(hendelse, command.defaultHendelseMetadata(), tx)
                sakStatistikkService.lagre(
                    hendelse = StatistikkEvent.Behandling.Tilbakekreving.TilAttestering(
                        tilbakekrevingsbehandling = behandling,
                        sakstype = sak.type,
                    ),
                    kode6Vurdering,
                    tx,
                )
                hendelse.applyToState(behandling).right()
            }
        }
    }
}
