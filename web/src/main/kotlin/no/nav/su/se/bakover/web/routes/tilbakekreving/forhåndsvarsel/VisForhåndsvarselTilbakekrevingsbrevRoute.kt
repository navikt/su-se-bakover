package no.nav.su.se.bakover.web.routes.tilbakekreving.forhåndsvarsel

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import dokument.domain.KunneIkkeLageDokument
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.extensions.toNonEmptyList
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.correlationId
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withSakId
import no.nav.su.se.bakover.common.infrastructure.web.withTilbakekrevingId
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.tilbakekreving.TILBAKEKREVING_PATH
import no.nav.su.se.bakover.web.routes.tilbakekreving.ikkeTilgangTilSak
import no.nav.su.se.bakover.web.routes.tilbakekreving.manglerBrukkerroller
import org.slf4j.LoggerFactory
import tilbakekreving.application.service.forhåndsvarsel.ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingService
import tilbakekreving.domain.TilbakekrevingsbehandlingId
import tilbakekreving.domain.forhåndsvarsel.ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingCommand
import tilbakekreving.domain.forhåndsvarsel.KunneIkkeForhåndsviseForhåndsvarsel
import java.util.UUID

data class ForhåndsvisBody(
    val versjon: Long,
    val fritekst: String?,
    val dødsbo: Boolean,
) {
    fun toCommand(
        sakId: UUID,
        behandlingsId: UUID,
        utførtAv: NavIdentBruker.Saksbehandler,
        correlationId: CorrelationId,
        brukerroller: List<Brukerrolle>,
    ): Either<Resultat, ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingCommand> {
        val validatedBrukerroller = Either.catch { brukerroller.toNonEmptyList() }.getOrElse {
            return manglerBrukkerroller.left()
        }

        return ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingCommand(
            sakId = sakId,
            behandlingId = TilbakekrevingsbehandlingId(value = behandlingsId),
            utførtAv = utførtAv,
            correlationId = correlationId,
            brukerroller = validatedBrukerroller,
            klientensSisteSaksversjon = Hendelsesversjon(value = versjon),
            fritekst = fritekst,
            dødsbo = dødsbo,
        ).right()
    }
}

internal fun Route.visForhåndsvarselTilbakekrevingsbrev(
    service: ForhåndsvisForhåndsvarselTilbakekrevingsbehandlingService,
) {
    val log = LoggerFactory.getLogger(this::class.java)
    post("$TILBAKEKREVING_PATH/{tilbakekrevingsId}/forhandsvarsel/forhandsvis") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withSakId { sakId ->
                call.withTilbakekrevingId { tilbakekrevingId ->
                    call.withValidertBody<ForhåndsvisBody>(log) { body ->
                        either {
                            val command = body.toCommand(
                                sakId = sakId,
                                behandlingsId = tilbakekrevingId,
                                utførtAv = call.suUserContext.saksbehandler,
                                correlationId = call.correlationId,
                                brukerroller = call.suUserContext.roller.toNonEmptyList(),
                            ).bind()
                            service.forhåndsvisBrev(command).mapLeft { feil -> feil.tilResultat() }.bind()
                        }.fold(
                            ifLeft = { feil -> call.svar(feil) },
                            ifRight = { dokument -> call.respondBytes(dokument.getContent(), ContentType.Application.Pdf) },
                        )
                    }
                }
            }
        }
    }
}

internal fun KunneIkkeForhåndsviseForhåndsvarsel.tilResultat(): Resultat = when (this) {
    is KunneIkkeForhåndsviseForhåndsvarsel.IkkeTilgang -> ikkeTilgangTilSak

    // dobbel-impl av [forhådsvarsleTilbakekrevingRoute]
    is KunneIkkeForhåndsviseForhåndsvarsel.FeilVedDokumentGenerering -> when (this.kunneIkkeLageDokument) {
        is KunneIkkeLageDokument.FantIkkePerson -> Feilresponser.fantIkkePerson.copy(
            httpCode = HttpStatusCode.InternalServerError,
        )
        is KunneIkkeLageDokument.KunneIkkeHenteNavnForSaksbehandlere -> Feilresponser.fantIkkeSaksbehandlerEllerAttestant.copy(
            httpCode = HttpStatusCode.InternalServerError,
        )

        is KunneIkkeLageDokument.FeilVedGenereringAvPdf -> Feilresponser.feilVedGenereringAvDokument
        is KunneIkkeLageDokument.FeilVedGenereringAvForside -> Feilresponser.feilVedGenereringAvDokument
        is KunneIkkeLageDokument.FeilVedSammenslåingAvPdfOgVedlegg -> Feilresponser.feilVedGenereringAvDokument
    }

    KunneIkkeForhåndsviseForhåndsvarsel.UlikVersjon -> Feilresponser.utdatertVersjon
    KunneIkkeForhåndsviseForhåndsvarsel.FantIkkeBehandling -> Feilresponser.fantIkkeBehandling
}
