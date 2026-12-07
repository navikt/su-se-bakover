package no.nav.su.se.bakover.web.routes.tilbakekreving.forhåndsvarsel

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.merge
import arrow.core.raise.either
import arrow.core.right
import dokument.domain.KunneIkkeLageDokument
import io.ktor.http.HttpStatusCode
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
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withSakId
import no.nav.su.se.bakover.common.infrastructure.web.withTilbakekrevingId
import no.nav.su.se.bakover.domain.mottaker.LagreMottaker
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.tilbakekreving.TILBAKEKREVING_PATH
import no.nav.su.se.bakover.web.routes.tilbakekreving.ikkeTilgangTilSak
import no.nav.su.se.bakover.web.routes.tilbakekreving.manglerBrukkerroller
import org.slf4j.LoggerFactory
import tilbakekreving.application.service.forhåndsvarsel.ForhåndsvarsleTilbakekrevingsbehandlingService
import tilbakekreving.domain.TilbakekrevingsbehandlingId
import tilbakekreving.domain.forhåndsvarsel.ForhåndsvarselTilbakekrevingsbehandlingCommand
import tilbakekreving.domain.forhåndsvarsel.KunneIkkeForhåndsvarsle
import tilbakekreving.presentation.api.common.TilbakekrevingsbehandlingJson.Companion.toStringifiedJson
import java.util.UUID

data class Body(
    val versjon: Long,
    val fritekst: String,
    val dødsbo: LagreMottaker?,
) {
    fun toCommand(
        sakId: UUID,
        behandlingsId: UUID,
        utførtAv: NavIdentBruker.Saksbehandler,
        correlationId: CorrelationId,
        brukerroller: List<Brukerrolle>,
    ): Either<Resultat, ForhåndsvarselTilbakekrevingsbehandlingCommand> {
        val validatedBrukerroller = Either.catch { brukerroller.toNonEmptyList() }.getOrElse {
            return manglerBrukkerroller.left()
        }
        // Brevet har en overskrift over friteksten, så forhåndsvarselet skal ikke sendes uten fritekst.
        if (fritekst.isBlank()) {
            return HttpStatusCode.BadRequest.errorJson(
                message = "Må fylle ut minst et tegn i fritekstfeltet",
                code = "mangler_fritekst",
            ).left()
        }

        return ForhåndsvarselTilbakekrevingsbehandlingCommand(
            sakId = sakId,
            behandlingId = TilbakekrevingsbehandlingId(value = behandlingsId),
            utførtAv = utførtAv,
            correlationId = correlationId,
            brukerroller = validatedBrukerroller,
            klientensSisteSaksversjon = Hendelsesversjon(value = versjon),
            fritekst = fritekst,
        ).right()
    }
}

internal fun Route.forhåndsvarsleTilbakekrevingRoute(
    forhåndsvarsleTilbakekrevingsbehandlingService: ForhåndsvarsleTilbakekrevingsbehandlingService,
) {
    val log = LoggerFactory.getLogger(this::class.java)
    post("$TILBAKEKREVING_PATH/{tilbakekrevingsId}/forhandsvarsel") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withSakId { sakId ->
                call.withTilbakekrevingId { tilbakekrevingId ->
                    call.withValidertBody<Body>(log) { body ->
                        either {
                            val command = body.toCommand(
                                sakId = sakId,
                                behandlingsId = tilbakekrevingId,
                                utførtAv = call.suUserContext.saksbehandler,
                                correlationId = call.correlationId,
                                brukerroller = call.suUserContext.roller.toNonEmptyList(),
                            ).bind()
                            val behandling = forhåndsvarsleTilbakekrevingsbehandlingService.forhåndsvarsle(command, body.dødsbo)
                                .mapLeft { feil -> feil.tilResultat() }.bind()
                            Resultat.json(HttpStatusCode.Created, behandling.toStringifiedJson())
                        }.merge().let { resultat -> call.svar(resultat) }
                    }
                }
            }
        }
    }
}

internal fun KunneIkkeForhåndsvarsle.tilResultat(): Resultat = when (this) {
    is KunneIkkeForhåndsvarsle.IkkeTilgang -> ikkeTilgangTilSak

    // dobbel-impl av [KunneIkkeLageDokumentErrorMapper.kt] i web
    is KunneIkkeForhåndsvarsle.FeilVedDokumentGenerering -> when (this.kunneIkkeLageDokument) {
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

    KunneIkkeForhåndsvarsle.KunneIkkeLagreMottakerDødsbo -> Feilresponser.feilVedLagringAvMottakerDødsbo
    KunneIkkeForhåndsvarsle.UlikVersjon -> Feilresponser.utdatertVersjon
}
