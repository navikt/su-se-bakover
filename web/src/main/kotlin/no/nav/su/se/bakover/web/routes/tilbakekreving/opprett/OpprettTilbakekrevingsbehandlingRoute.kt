package no.nav.su.se.bakover.web.routes.tilbakekreving.opprett

import arrow.core.Either
import arrow.core.merge
import arrow.core.raise.either
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.extensions.toNonEmptyList
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.correlationId
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withSakId
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.tilbakekreving.TILBAKEKREVING_PATH
import no.nav.su.se.bakover.web.routes.tilbakekreving.ikkeTilgangTilSak
import no.nav.su.se.bakover.web.routes.tilbakekreving.ingenUteståendeKravgrunnlag
import org.slf4j.LoggerFactory
import person.domain.KunneIkkeHentePerson
import tilbakekreving.application.service.opprett.OpprettTilbakekrevingsbehandlingService
import tilbakekreving.domain.opprettelse.KunneIkkeOppretteTilbakekrevingsbehandling
import tilbakekreving.domain.opprettelse.OpprettTilbakekrevingsbehandlingCommand
import tilbakekreving.presentation.api.common.TilbakekrevingsbehandlingJson.Companion.toStringifiedJson
import java.util.UUID

data class OpprettTilbakekrevingRequest(
    val versjon: Long,
    val relatertId: String,
)

internal fun Route.opprettTilbakekrevingsbehandlingRoute(
    opprettTilbakekrevingsbehandlingService: OpprettTilbakekrevingsbehandlingService,
) {
    val log = LoggerFactory.getLogger(this::class.java)
    post("$TILBAKEKREVING_PATH/ny") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withSakId { sakId ->
                call.withValidertBody<OpprettTilbakekrevingRequest>(log) { body ->
                    either {
                        val relatertId = Either.catch { UUID.fromString(body.relatertId) }.mapLeft {
                            HttpStatusCode.BadRequest.errorJson(
                                "Ugyldig relatertId",
                                "ugyldig_relatert_id",
                            )
                        }.bind()
                        val behandling = opprettTilbakekrevingsbehandlingService.opprett(
                            command = OpprettTilbakekrevingsbehandlingCommand(
                                sakId = sakId,
                                opprettetAv = call.suUserContext.saksbehandler,
                                correlationId = call.correlationId,
                                brukerroller = call.suUserContext.roller.toNonEmptyList(),
                                klientensSisteSaksversjon = Hendelsesversjon(body.versjon),
                                relatertId = relatertId,
                            ),
                        ).mapLeft { feil -> feil.tilResultat() }.bind()
                        Resultat.json(HttpStatusCode.Created, behandling.toStringifiedJson())
                    }.merge().let { resultat -> call.svar(resultat) }
                }
            }
        }
    }
}

private fun KunneIkkeOppretteTilbakekrevingsbehandling.tilResultat(): Resultat = when (this) {
    is KunneIkkeOppretteTilbakekrevingsbehandling.IngenUteståendeKravgrunnlag -> ingenUteståendeKravgrunnlag
    is KunneIkkeOppretteTilbakekrevingsbehandling.IkkeTilgang -> ikkeTilgangTilSak
    is KunneIkkeOppretteTilbakekrevingsbehandling.FinnesAlleredeEnÅpenBehandling -> Feilresponser.harAlleredeÅpenBehandling
    is KunneIkkeOppretteTilbakekrevingsbehandling.FeilVedHentingAvPerson -> this.feil.tilResultat()
    is KunneIkkeOppretteTilbakekrevingsbehandling.FeilVedOpprettelseAvOppgave -> Feilresponser.kunneIkkeOppretteOppgave
    is KunneIkkeOppretteTilbakekrevingsbehandling.UlikVersjon -> Feilresponser.utdatertVersjon
    is KunneIkkeOppretteTilbakekrevingsbehandling.ManglerVedtaksgrunnlag -> Feilresponser.manglerVedtaksgrunnlag
}

// dobbel-impl av person routes
internal fun KunneIkkeHentePerson.tilResultat(): Resultat = when (this) {
    KunneIkkeHentePerson.FantIkkePerson -> Feilresponser.fantIkkePerson
    KunneIkkeHentePerson.IkkeTilgangTilPerson -> Feilresponser.ikkeTilgangTilPerson
    KunneIkkeHentePerson.Ukjent -> Feilresponser.feilVedOppslagPåPerson
}
