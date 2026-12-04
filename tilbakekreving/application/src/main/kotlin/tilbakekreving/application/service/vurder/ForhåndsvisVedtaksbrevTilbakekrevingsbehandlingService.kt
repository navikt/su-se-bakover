package tilbakekreving.application.service.vurder

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import dokument.domain.Brevtype
import dokument.domain.brev.BrevService
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.fritekst.FritekstType
import no.nav.su.se.bakover.domain.mottaker.MottakerIdentifikator
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.mottaker.ReferanseTypeMottaker
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.sak.hentTilbakekrevingsbehandling
import tilbakekreving.domain.TilbakekrevingsbehandlingTilAttestering
import tilbakekreving.domain.vedtaksbrev.ForhåndsvisVedtaksbrevCommand
import tilbakekreving.domain.vedtaksbrev.KunneIkkeForhåndsviseVedtaksbrev
import tilbakekreving.domain.vedtaksbrev.VedtaksbrevTilbakekrevingsbehandlingDokumentCommand
import tilgangstyring.application.TilgangstyringService

class ForhåndsvisVedtaksbrevTilbakekrevingsbehandlingService(
    private val tilgangstyring: TilgangstyringService,
    private val sakService: SakService,
    private val brevService: BrevService,
    private val fritekstService: FritekstService,
    private val mottakerService: MottakerService,
) {
    fun forhåndsvisVedtaksbrev(
        command: ForhåndsvisVedtaksbrevCommand,
    ): Either<KunneIkkeForhåndsviseVedtaksbrev, PdfA> {
        tilgangstyring.assertHarTilgangTilSak(command.sakId).onLeft {
            return KunneIkkeForhåndsviseVedtaksbrev.IkkeTilgang(it).left()
        }

        val sak = sakService.hentSak(command.sakId).getOrElse {
            throw IllegalStateException("Kunne ikke oppdatere vedtaksbrev for tilbakekrevingsbehandling, fant ikke sak. Kommandoen var: $command")
        }

        val behandling = sak.hentTilbakekrevingsbehandling(command.behandlingId)
            ?: return KunneIkkeForhåndsviseVedtaksbrev.FantIkkeBehandling.left()

        val fritekst = fritekstService.hentFritekst(
            referanseId = command.behandlingId.value,
            type = FritekstType.VEDTAKSBREV_TILBAKEKREVING,
            sessionContext = null,
        ).map { it.fritekst }
            .getOrElse { "" }

        val dødsbo = mottakerService.hentMottaker(
            mottakerIdentifikator = MottakerIdentifikator(
                referanseType = ReferanseTypeMottaker.DØDSBO_TILBAKEKREVING,
                referanseId = behandling.id.value,
                brevtype = Brevtype.VEDTAK,
            ),
            sakId = sak.id,
        ).getOrElse {
            // TODO: sjekk om denne kaster feilaktig på andre enn dødsbo
            return KunneIkkeForhåndsviseVedtaksbrev.FeilVedGenereringAvDokument.left()
        }

        val dokumentCommand = VedtaksbrevTilbakekrevingsbehandlingDokumentCommand(
            fødselsnummer = sak.fnr,
            saksnummer = sak.saksnummer,
            sakstype = sak.type,
            correlationId = command.correlationId,
            sakId = sak.id,
            saksbehandler = when (behandling) {
                is TilbakekrevingsbehandlingTilAttestering -> behandling.sendtTilAttesteringAv
                else -> command.utførtAv
            },
            attestant = when (behandling) {
                // Attestanten forhåndsviser brevet, men command.utførtAv er typet som Saksbehandler
                is TilbakekrevingsbehandlingTilAttestering -> NavIdentBruker.Attestant(command.utførtAv.navIdent)
                else -> null
            },
            vurderingerMedKrav = behandling.vurderingerMedKrav
                ?: return KunneIkkeForhåndsviseVedtaksbrev.VurderingerFinnesIkkePåBehandlingen.left(),
            skalTilbakekreve = behandling.vurderingerMedKrav?.minstEnPeriodeSkalTilbakekreves()
                ?: throw IllegalStateException("Kravgrunnlag for tilbakekreving ${behandling.id} mangler periode på kravgrunnlag"),
            fritekst = fritekst,
            dødsbo = dødsbo != null,
        )

        return brevService.lagDokumentPdf(
            command = dokumentCommand,
        )
            .map { it.generertDokument }
            .mapLeft {
                KunneIkkeForhåndsviseVedtaksbrev.FeilVedGenereringAvDokument
            }
    }
}
