package tilbakekreving.application.service.underkjenn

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
import tilbakekreving.domain.underkjenn
import tilbakekreving.domain.underkjennelse.KunneIkkeUnderkjenne
import tilbakekreving.domain.underkjennelse.UnderkjennTilbakekrevingsbehandlingCommand
import tilgangstyring.application.TilgangstyringService
import java.time.Clock

class UnderkjennTilbakekrevingsbehandlingService(
    private val sessionFactory: SessionFactory,
    private val tilgangstyring: TilgangstyringService,
    private val sakService: SakService,
    private val clock: Clock,
    private val tilbakekrevingsbehandlingRepo: TilbakekrevingsbehandlingRepo,
    private val sakStatistikkService: SakStatistikkService,
) {
    private val log = LoggerFactory.getLogger(this::class.java)

    fun underkjenn(command: UnderkjennTilbakekrevingsbehandlingCommand): Either<KunneIkkeUnderkjenne, UnderBehandling> {
        tilgangstyring.assertHarTilgangTilSak(command.sakId).onLeft {
            return KunneIkkeUnderkjenne.IkkeTilgang(it).left()
        }

        val sak = sakService.hentSak(command.sakId).getOrElse {
            throw IllegalStateException("Kunne ikke underkjenne ${command.behandlingsId.value}, fant ikke sak ${command.sakId}")
        }
        if (sak.versjon != command.klientensSisteSaksversjon) {
            log.info("Underkjenning av tilbakekreving - Sakens versjon (${sak.versjon}) er ulik saksbehandlers versjon. Command: $command")
        }

        val behandling = (
            sak.behandlinger.tilbakekrevinger.hent(command.behandlingsId)
                ?: throw IllegalStateException("Kunne ikke underkjenne tilbakekrevingsbehandling ${command.behandlingsId}, fant ikke tilbakekrevingsbehandling på sak. Command: $command")
            ).let {
            it as? TilbakekrevingsbehandlingTilAttestering
                ?: throw IllegalStateException("Kunne ikke underkjenne tilbakekrevingsbehandling ${command.behandlingsId}, behandlingen er ikke i tilstanden til attestering. Command: $command")
        }

        val kode6Vurdering = sakStatistikkService.vurderKode6ForTilbakekreving(sak, behandling.kravgrunnlag)

        return behandling.underkjenn(
            nesteVersjon = sak.versjon.inc(),
            clock = clock,
            utførtAv = command.utførtAv,
            grunn = command.grunn,
            kommentar = command.kommentar,
        ).let { (hendelse, underkjentBehandling) ->
            sessionFactory.withTransactionContext { tx ->
                tilbakekrevingsbehandlingRepo.lagre(hendelse, command.toDefaultHendelsesMetadata(), tx)
                sakStatistikkService.lagre(
                    StatistikkEvent.Behandling.Tilbakekreving.Underkjent(
                        tilbakekrevingsbehandling = underkjentBehandling,
                        sakstype = sak.type,
                    ),
                    kode6Vurdering,
                    tx,
                )
                underkjentBehandling.right()
            }
        }
    }
}
