package no.nav.su.se.bakover.web.routes.vedtak

import behandling.søknadsbehandling.presentation.tilResultat
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpStatusCode.Companion.BadRequest
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withBehandlingId
import no.nav.su.se.bakover.common.infrastructure.web.withBody
import no.nav.su.se.bakover.common.infrastructure.web.withSakId
import no.nav.su.se.bakover.common.infrastructure.web.withVedtakId
import no.nav.su.se.bakover.domain.klage.relatertId.FantIkkeRelatertKlageId
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak
import no.nav.su.se.bakover.vedtak.application.KunneIkkeOppdatereOmgjøringsbehandling
import no.nav.su.se.bakover.vedtak.application.NySøknadCommandOmgjøring
import no.nav.su.se.bakover.vedtak.application.VedtakService
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.sak.SAK_PATH
import no.nav.su.se.bakover.web.routes.søknadsbehandling.jsonBody
import org.slf4j.LoggerFactory
import vedtak.domain.KunneIkkeStarteNySøknadsbehandling
import vilkår.formue.domain.FormuegrenserFactory

internal const val VEDTAK_PATH = "$SAK_PATH/{sakId}/vedtak"

fun Route.vedtakRoutes(
    vedtakService: VedtakService,
    formuegrenserFactory: FormuegrenserFactory,
) {
    data class Body(
        val omgjøringsårsak: String? = null,
        val omgjøringsgrunn: String? = null,
        val klageId: String? = null,
    )
    post("$VEDTAK_PATH/{vedtakId}/nySoknadsbehandling") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withSakId { sakId ->
                call.withVedtakId { vedtakId ->
                    call.withBody<Body> { body ->
                        vedtakService.startNySøknadsbehandlingForAvslag(
                            sakId,
                            vedtakId,
                            call.suUserContext.saksbehandler,
                            NySøknadCommandOmgjøring(body.omgjøringsårsak, body.omgjøringsgrunn, body.klageId),
                        )
                            .fold(
                                ifLeft = { call.svar(it.tilResultat()) },
                                ifRight = { call.svar(HttpStatusCode.Created.jsonBody(it, formuegrenserFactory)) },
                            )
                    }
                }
            }
        }
    }

    val log = LoggerFactory.getLogger(this::class.java)

    put("$VEDTAK_PATH/{behandlingId}/omgjoring") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withSakId { sakId ->
                call.withBehandlingId { behandlingId ->
                    call.withValidertBody<Body> (log) { body ->
                        vedtakService.oppdaterOmgjøringsårsakOgGrunn(
                            sakId,
                            behandlingId,
                            call.suUserContext.saksbehandler,
                            NySøknadCommandOmgjøring(body.omgjøringsårsak, body.omgjøringsgrunn, body.klageId),
                        )
                            .fold(
                                ifLeft = { call.svar(it.tilResultat()) },
                                ifRight = { call.svar(HttpStatusCode.OK.jsonBody(it, formuegrenserFactory)) },
                            )
                    }
                }
            }
        }
    }
}

internal fun KunneIkkeStarteNySøknadsbehandling.tilResultat(): Resultat = when (this) {
    KunneIkkeStarteNySøknadsbehandling.FantIkkeVedtak -> Feilresponser.fantIkkeVedtak
    KunneIkkeStarteNySøknadsbehandling.FantIkkeSak -> Feilresponser.fantIkkeSak
    is KunneIkkeStarteNySøknadsbehandling.FeilVedOpprettelseAvSøknadsbehandling -> this.feil.tilResultat()
    KunneIkkeStarteNySøknadsbehandling.VedtakErIkkeAvslag -> BadRequest.errorJson(
        "Kan ikke starte ny søknadsbehandling på et vedtak som ikke er avslag",
        "vedtak_er_ikke_avslag",
    )

    is KunneIkkeStarteNySøknadsbehandling.FeilVedHentingAvPersonForOpprettelseAvOppgave -> Feilresponser.kunneIkkeOppretteOppgave
    KunneIkkeStarteNySøknadsbehandling.FeilVedOpprettelseAvOppgave -> Feilresponser.kunneIkkeOppretteOppgave
    KunneIkkeStarteNySøknadsbehandling.ÅpenBehandlingFinnes -> BadRequest.errorJson(
        "Kan ikke starte ny søknadsbehandling når det allerede finnes en åpen søknadsbehandling",
        "åpen_behandling_finnes",
    )

    KunneIkkeStarteNySøknadsbehandling.MåHaGyldingOmgjøringsgrunn -> Feilresponser.Omgjøring.måHaomgjøringsgrunn
    KunneIkkeStarteNySøknadsbehandling.UgyldigRevurderingsÅrsak -> BadRequest.errorJson(
        "Ugyldig revurderingsårsak",
        "ugyldig_revurderingsårsak",
    )
    KunneIkkeStarteNySøknadsbehandling.KlageErAlleredeKnyttetTilBehandling -> BadRequest.errorJson(
        "Klage er allerede knyttet til en behandling",
        "klage_er_allerede_knyttet_til_behandling",
    )
    KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstilt -> BadRequest.errorJson(
        "Klagen er ikke ferdigstilt",
        "klage_er_ikke_ferdigstilt",
    )
    KunneIkkeStarteNySøknadsbehandling.KlageMåFinnesForKnytning -> BadRequest.errorJson(
        "Klagen finnes ikke",
        "klagen_finnes_ikke",
    )
    KunneIkkeStarteNySøknadsbehandling.UlikOmgjøringsgrunn -> BadRequest.errorJson(
        "Må ha lik omgjøringsgrunn",
        "ulik_omgjøringsgrunn",
    )

    KunneIkkeStarteNySøknadsbehandling.KlageUgyldigUUID -> BadRequest.errorJson(
        "Ugyldig klage id",
        "klage_ugyldig_uuid",
    )

    KunneIkkeStarteNySøknadsbehandling.IngenAvsluttedeKlageHendelserFraKA ->
        BadRequest.errorJson(
            "Ingen hendelser fra Kabal er registrert av typen avsluttet",
            "ingen_avsluttet_klagehendelser_fra_kabal",
        )

    KunneIkkeStarteNySøknadsbehandling.IngenKlageHendelserFraKA ->
        BadRequest.errorJson(
            "Ingen hendelser fra Kabal er registrert av noen type",
            "ingen_klagehendelser_fra_kabal_finnes",
        )

    KunneIkkeStarteNySøknadsbehandling.IngenTrygderettenAvsluttetHendelser ->
        BadRequest.errorJson(
            "Ingen hendelser fra Kabal er registrert av typen avsluttetTrygderetten, vi trenger denne for å vite at KABAL har ferdigbehandlet hendelsen. Mener du dette er feil så si i fra.",
            "ingen_klagehendelser_fra_kabal_avsluttetTrygderetten",
        )

    KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstiltOmgjortKlage ->
        BadRequest.errorJson(
            "Klagen er ikke ferdigstilt for omgjøring i vedtaksenhet",
            "klagen_er_ikke_ferdigstilt_for_omgjort_klage",
        )

    KunneIkkeStarteNySøknadsbehandling.KlageErIkkeOversendt ->
        BadRequest.errorJson(
            "Klagen er ikke i oversendt tilstand, oversending kan ta litt tid.",
            "klagen_er_ikke_oversendt",
        )

    KunneIkkeStarteNySøknadsbehandling.MåhaOmgjøringsgrunn ->
        BadRequest.errorJson(
            "Må ha omgjøringsgrunn",
            "må_ha_omgjøringsgrunn",
        )

    KunneIkkeStarteNySøknadsbehandling.UgyldigBegrunnelseRevurderingsÅrsak ->
        BadRequest.errorJson(
            "Ugyldig begrunnelse for revurderingsårsak",
            "ugyldig_begrunnelse_revurderingsårsak",
        )

    KunneIkkeStarteNySøknadsbehandling.UgyldigÅrsakRevurderingsÅrsak ->
        BadRequest.errorJson(
            "Ugyldig årsak for revurdering",
            "ugyldig_årsak_revurderingsårsak",
        )
}

internal fun KunneIkkeOppdatereOmgjøringsbehandling.tilResultat(): Resultat =
    when (this) {
        KunneIkkeOppdatereOmgjøringsbehandling.FantIkkeSak -> Feilresponser.fantIkkeSak
        KunneIkkeOppdatereOmgjøringsbehandling.FantIkkeBehandling -> Feilresponser.fantIkkeBehandling
        KunneIkkeOppdatereOmgjøringsbehandling.BehandlingErIkkeOmgjøring -> BadRequest.errorJson(
            "Behandlingen er ikke en omgjøringsbehandling",
            "behandlingen_er_ikke_omgjøring",
        )

        KunneIkkeOppdatereOmgjøringsbehandling.BehandlingErIkkeÅpen -> BadRequest.errorJson(
            "Behandlingen er ikke åpen",
            "behandlingen_er_ikke_åpen",
        )

        KunneIkkeOppdatereOmgjøringsbehandling.UgyldigOmgjøringsårsak -> BadRequest.errorJson(
            "Ugyldig omgjøringsårsak",
            "ugyldig_omgjøringsårsak",
        )

        KunneIkkeOppdatereOmgjøringsbehandling.MåHaGyldigOmgjøringsgrunn -> BadRequest.errorJson(
            "Må ha gyldig omgjøringsgrunn",
            "må_ha_gyldig_omgjøringsgrunn",
        )

        KunneIkkeOppdatereOmgjøringsbehandling.FlereKlagerKnyttetTilBehandling -> BadRequest.errorJson(
            "Flere klager er knyttet til samme behandling",
            "flere_klager_knyttet_til_samme_behandling",
        )
        KunneIkkeOppdatereOmgjøringsbehandling.BehandlingKanIkkeRedigeres -> BadRequest.errorJson(
            "Behandlingen kan ikke redigeres i nåværende tilstand",
            "behandlingen_kan_ikke_redigeres",
        )

        is KunneIkkeOppdatereOmgjøringsbehandling.UgyldigKlagekobling -> feil.tilResultat()
    }

internal fun FantIkkeRelatertKlageId.tilResultat(): Resultat =
    when (this) {
        FantIkkeRelatertKlageId.UlikOmgjøringsgrunn ->
            KunneIkkeStarteNySøknadsbehandling.UlikOmgjøringsgrunn
        FantIkkeRelatertKlageId.KlageErIkkeFerdigstilt ->
            KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstilt
        FantIkkeRelatertKlageId.KlageErIkkeFerdigstiltOmgjortKlage ->
            KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstiltOmgjortKlage
        FantIkkeRelatertKlageId.KlageErIkkeOversendt ->
            KunneIkkeStarteNySøknadsbehandling.KlageErIkkeOversendt
        FantIkkeRelatertKlageId.IngenAvsluttedeKlageHendelserFraKA ->
            KunneIkkeStarteNySøknadsbehandling.IngenAvsluttedeKlageHendelserFraKA
        FantIkkeRelatertKlageId.IngenKlageHendelserFraKA ->
            KunneIkkeStarteNySøknadsbehandling.IngenKlageHendelserFraKA
        FantIkkeRelatertKlageId.IngenTrygderettenAvsluttetHendelser ->
            KunneIkkeStarteNySøknadsbehandling.IngenTrygderettenAvsluttetHendelser
        FantIkkeRelatertKlageId.KlageErAlleredeKnyttetTilBehandling ->
            KunneIkkeStarteNySøknadsbehandling.KlageErAlleredeKnyttetTilBehandling
        FantIkkeRelatertKlageId.KlageMåFinnesForKnytning ->
            KunneIkkeStarteNySøknadsbehandling.KlageMåFinnesForKnytning
        FantIkkeRelatertKlageId.KlageUgyldigUUID ->
            KunneIkkeStarteNySøknadsbehandling.KlageUgyldigUUID
        FantIkkeRelatertKlageId.MåhaOmgjøringsgrunn ->
            KunneIkkeStarteNySøknadsbehandling.MåhaOmgjøringsgrunn
        is FantIkkeRelatertKlageId.UgyldigRevurderingsårsak ->
            when (feil) {
                Revurderingsårsak.UgyldigRevurderingsårsak.UgyldigBegrunnelse ->
                    KunneIkkeStarteNySøknadsbehandling.UgyldigBegrunnelseRevurderingsÅrsak
                Revurderingsårsak.UgyldigRevurderingsårsak.UgyldigÅrsak ->
                    KunneIkkeStarteNySøknadsbehandling.UgyldigÅrsakRevurderingsÅrsak
            }
    }.tilResultat()
