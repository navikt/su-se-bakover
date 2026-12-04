package no.nav.su.se.bakover.web.routes.søknad

import arrow.core.merge
import arrow.core.raise.either
import behandling.søknadsbehandling.presentation.tilResultat
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode.Companion.BadRequest
import io.ktor.http.HttpStatusCode.Companion.Created
import io.ktor.http.HttpStatusCode.Companion.Forbidden
import io.ktor.http.HttpStatusCode.Companion.InternalServerError
import io.ktor.http.HttpStatusCode.Companion.OK
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import no.nav.su.se.bakover.common.audit.AuditLogEvent
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser.behandlingMåHaSaksebehandler
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser.fantIkkeSak
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser.fantIkkeSøknad
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.audit
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.receiveTextUTF8
import no.nav.su.se.bakover.common.infrastructure.web.sikkerlogg
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withStringParam
import no.nav.su.se.bakover.common.infrastructure.web.withSøknadId
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.domain.revurdering.brev.BrevvalgBehandling
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedOpprettelseAvBoforhold
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedOpprettelseAvFormue
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedOpprettelseAvOppholdstillatelse
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedOpprettelseAvSøknadinnhold
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedValideringAvBoforholdOgEktefelle
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.FeilVedValideringAvOppholdstillatelseOgOppholdstillatelseAlder
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.AvslagSøknadCmd
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.KunneIkkeAvslåSøknad
import no.nav.su.se.bakover.service.søknad.AvslåSøknadManglendeDokumentasjonService
import no.nav.su.se.bakover.service.søknad.KunneIkkeLageSøknadPdf
import no.nav.su.se.bakover.service.søknad.KunneIkkeOppretteSøknad
import no.nav.su.se.bakover.service.søknad.SøknadService
import no.nav.su.se.bakover.service.søknad.lukk.LukkSøknadService
import no.nav.su.se.bakover.web.inputvalidation.UgyldigInput
import no.nav.su.se.bakover.web.inputvalidation.UgyldigInputValideringFeilResponse
import no.nav.su.se.bakover.web.inputvalidation.UgyldigInputValideringsfeil
import no.nav.su.se.bakover.web.inputvalidation.sti
import no.nav.su.se.bakover.web.inputvalidation.tilUgyldigFeltMelding
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.dokument.tilResultat
import no.nav.su.se.bakover.web.routes.sak.SakJson.Companion.toJson
import no.nav.su.se.bakover.web.routes.søknad.lukk.FeilVedLukkSøknad
import no.nav.su.se.bakover.web.routes.søknad.lukk.LukkSøknadInputHandler
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.EktefelleJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.FeilVedOpprettelseAvEktefelleJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.ForNavJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.FormueJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.InntektOgPensjonJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.KjøretøyJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.KunneIkkeLageSøknadinnhold
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.OppholdstillatelseJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.PensjonsOrdningBeløpJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.SøknadsinnholdAlderJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.SøknadsinnholdJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.SøknadsinnholdUføreJson
import no.nav.su.se.bakover.web.routes.søknad.søknadinnholdJson.TrygdeytelserIUtlandetJson
import no.nav.su.se.bakover.web.routes.søknadsbehandling.SøknadsbehandlingJson
import no.nav.su.se.bakover.web.routes.søknadsbehandling.attester.tilResultat
import no.nav.su.se.bakover.web.routes.søknadsbehandling.iverksett.tilResultat
import no.nav.su.se.bakover.web.routes.søknadsbehandling.toJson
import no.nav.su.se.bakover.web.routes.vilkår.opplysningsplikt.tilResultat
import org.slf4j.LoggerFactory
import vilkår.formue.domain.FormuegrenserFactory
import java.time.Clock

const val SØKNAD_PATH = "/soknad"

data class AvslagBody(val fritekst: String)

private val søknadsinnholdMaksLengde = mapOf(
    sti(SøknadsinnholdJson::oppholdstillatelse, OppholdstillatelseJson::statsborgerskapAndreLandFritekst) to 500,
    sti(SøknadsinnholdJson::forNav, ForNavJson.Papirsøknad::annenGrunn) to 500,
    sti(SøknadsinnholdJson::formue, FormueJson::boligBrukesTil) to 1000,
    sti(SøknadsinnholdJson::formue, FormueJson::eiendomBrukesTil) to 1000,
    sti(SøknadsinnholdJson::formue, FormueJson::kjøretøy, KjøretøyJson::kjøretøyDeEier) to 100,
    sti(SøknadsinnholdJson::inntektOgPensjon, InntektOgPensjonJson::andreYtelserINav) to 500,
    sti(SøknadsinnholdJson::inntektOgPensjon, InntektOgPensjonJson::søktAndreYtelserIkkeBehandletBegrunnelse) to 1000,
    sti(SøknadsinnholdJson::inntektOgPensjon, InntektOgPensjonJson::trygdeytelserIUtlandet, TrygdeytelserIUtlandetJson::type) to 200,
    sti(SøknadsinnholdJson::inntektOgPensjon, InntektOgPensjonJson::trygdeytelserIUtlandet, TrygdeytelserIUtlandetJson::valuta) to 50,
    sti(SøknadsinnholdJson::inntektOgPensjon, InntektOgPensjonJson::pensjon, PensjonsOrdningBeløpJson::ordning) to 200,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::formue, FormueJson::boligBrukesTil) to 1000,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::formue, FormueJson::eiendomBrukesTil) to 1000,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::formue, FormueJson::kjøretøy, KjøretøyJson::kjøretøyDeEier) to 100,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::inntektOgPensjon, InntektOgPensjonJson::andreYtelserINav) to 500,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::inntektOgPensjon, InntektOgPensjonJson::søktAndreYtelserIkkeBehandletBegrunnelse) to 1000,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::inntektOgPensjon, InntektOgPensjonJson::trygdeytelserIUtlandet, TrygdeytelserIUtlandetJson::type) to 200,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::inntektOgPensjon, InntektOgPensjonJson::trygdeytelserIUtlandet, TrygdeytelserIUtlandetJson::valuta) to 50,
    sti(SøknadsinnholdJson::ektefelle, EktefelleJson::inntektOgPensjon, InntektOgPensjonJson::pensjon, PensjonsOrdningBeløpJson::ordning) to 200,
)

internal fun Route.søknadRoutes(
    søknadService: SøknadService,
    lukkSøknadService: LukkSøknadService,
    avslåSøknadManglendeDokumentasjonService: AvslåSøknadManglendeDokumentasjonService,
    clock: Clock,
    formuegrenserFactory: FormuegrenserFactory,
) {
    val log = LoggerFactory.getLogger(this::class.java)

    post("$SØKNAD_PATH/{type}") {
        authorize(Brukerrolle.Veileder, Brukerrolle.Saksbehandler) {
            call.withStringParam("type") { type ->
                call.withValidertBody<SøknadsinnholdJson>(log, maksLengde = søknadsinnholdMaksLengde) { søknadsinnholdJson ->
                    either {
                        validerSøknadstypePathMotBody(type, søknadsinnholdJson)?.let { ugyldigSøknadstype ->
                            raise(ugyldigSøknadstype)
                        }
                        val søknadsinnhold = søknadsinnholdJson.toSøknadsinnhold()
                            .mapLeft { kunneIkkeLageSøknadinnhold -> kunneIkkeLageSøknadinnhold.tilResultat() }
                            .bind()
                        val (saksnummer, søknad) = søknadService.nySøknad(
                            søknadsinnhold,
                            søknadsinnholdJson.forNav.identBruker(call),
                        )
                            .mapLeft { kunneIkkeOppretteSøknad -> kunneIkkeOppretteSøknad.tilResultat(type) }
                            .bind()
                        call.audit(søknad.fnr, AuditLogEvent.Action.CREATE, null)
                        call.sikkerlogg("Lagrer søknad ${søknad.id} på sak ${søknad.sakId}")
                        Resultat.json(
                            Created,
                            serialize(
                                OpprettetSøknadJson(
                                    saksnummer = saksnummer.nummer,
                                    søknad = søknad.toJson(),
                                ),
                            ),
                        )
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }
    }

    get("$SØKNAD_PATH/{søknadId}/utskrift") {
        authorize(Brukerrolle.Veileder, Brukerrolle.Saksbehandler) {
            call.withSøknadId { søknadId ->
                søknadService.hentSøknadPdf(søknadId).fold(
                    {
                        val responseMessage = when (it) {
                            KunneIkkeLageSøknadPdf.FantIkkeSøknad -> fantIkkeSøknad

                            KunneIkkeLageSøknadPdf.KunneIkkeLagePdf -> InternalServerError.errorJson(
                                "Kunne ikke lage PDF",
                                "kunne_ikke_lage_pdf",
                            )

                            KunneIkkeLageSøknadPdf.FantIkkePerson -> Feilresponser.fantIkkePerson
                            KunneIkkeLageSøknadPdf.FantIkkeSak -> fantIkkeSak
                            KunneIkkeLageSøknadPdf.KunneIkkeGenerereForside -> InternalServerError.errorJson(
                                "Kunne ikke generere forside",
                                "kunne_ikke_generere_forside",
                            )
                        }
                        call.svar(responseMessage)
                    },
                    {
                        // TODO jah: audit?
                        call.respondBytes(it.getContent(), ContentType.Application.Pdf)
                    },
                )
            }
        }
    }

    post("$SØKNAD_PATH/{søknadId}/lukk") {
        data class LukkSøknadResponse(
            val lukketSøknad: SøknadJson,
            val lukketSøknadsbehandling: SøknadsbehandlingJson?,
        )

        authorize(Brukerrolle.Saksbehandler) {
            call.withSøknadId { søknadId ->
                LukkSøknadInputHandler.handle(
                    body = call.receiveTextUTF8(),
                    søknadId = søknadId,
                    saksbehandler = NavIdentBruker.Saksbehandler(call.suUserContext.navIdent),
                    clock = clock,
                ).mapLeft {
                    when (it) {
                        FeilVedLukkSøknad.BodyErNull -> call.svar(Feilresponser.ugyldigBody)
                        FeilVedLukkSøknad.DeserializeFeil -> call.svar(Feilresponser.deserializeFeil)
                        FeilVedLukkSøknad.FritekstErnull -> call.svar(Feilresponser.fritesktErNull)
                        is FeilVedLukkSøknad.UgyldugInput -> call.svar(
                            BadRequest.errorJson(
                                it.ugyldigInput.tilUgyldigFeltMelding(),
                                UGYLDIG_FRITEKST_LUKK_SØKNAD,
                            ),
                        )
                    }
                }.map { request ->
                    lukkSøknadService.lukkSøknad(request).let {
                        call.audit(
                            berørtBruker = it.third,
                            action = AuditLogEvent.Action.UPDATE,
                            behandlingId = it.second?.id?.value ?: it.first.id,
                        )
                        call.sikkerlogg("Lukket søknad for søknad: $søknadId")
                        call.svar(
                            Resultat.json(
                                OK,
                                serialize(
                                    LukkSøknadResponse(
                                        lukketSøknad = it.first.toJson(),
                                        lukketSøknadsbehandling = it.second?.toJson(formuegrenserFactory),
                                    ),
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }

    post("$SØKNAD_PATH/{søknadId}/avslag") {
        authorize(Brukerrolle.Saksbehandler) {
            call.withSøknadId { søknadId ->
                call.withValidertBody<AvslagBody>(log) { body ->
                    either {
                        val avslåttSøknad = avslåSøknadManglendeDokumentasjonService.avslå(
                            command = AvslagSøknadCmd(
                                søknadId = søknadId,
                                saksbehandler = NavIdentBruker.Saksbehandler(call.suUserContext.navIdent),
                                fritekst = body.fritekst,
                                brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                                    bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                                ),
                            ),
                        )
                            .mapLeft { kunneIkkeAvslåSøknad -> kunneIkkeAvslåSøknad.tilResultat() }
                            .bind()
                        call.audit(avslåttSøknad.fnr, AuditLogEvent.Action.UPDATE, søknadId)
                        Resultat.json(OK, serialize(avslåttSøknad.toJson(clock, formuegrenserFactory)))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }
    }

    post("$SØKNAD_PATH/{søknadId}/avslag/brevutkast") {
        authorize(Brukerrolle.Saksbehandler) {
            call.withSøknadId { søknadId ->
                call.withValidertBody<AvslagBody>(log) { body ->
                    avslåSøknadManglendeDokumentasjonService.genererBrevForhåndsvisning(
                        AvslagSøknadCmd(
                            søknadId = søknadId,
                            saksbehandler = NavIdentBruker.Saksbehandler(call.suUserContext.navIdent),
                            fritekst = body.fritekst,
                            brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                                bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                            ),
                        ),
                    ).fold(
                        ifLeft = { kunneIkkeGenerereBrev -> call.svar(kunneIkkeGenerereBrev.tilResultat()) },
                        ifRight = { brev ->
                            call.audit(brev.first, AuditLogEvent.Action.ACCESS, søknadId)
                            call.respondBytes(brev.second.getContent(), ContentType.Application.Pdf)
                        },
                    )
                }
            }
        }
    }

    post("$SØKNAD_PATH/{søknadId}/lukk/brevutkast") {
        authorize(Brukerrolle.Saksbehandler) {
            call.withSøknadId { søknadId ->
                LukkSøknadInputHandler.handle(
                    body = call.receiveTextUTF8(),
                    søknadId = søknadId,
                    saksbehandler = NavIdentBruker.Saksbehandler(call.suUserContext.navIdent),
                    clock = clock,
                ).mapLeft {
                    when (it) {
                        FeilVedLukkSøknad.BodyErNull -> call.svar(Feilresponser.ugyldigBody)
                        FeilVedLukkSøknad.DeserializeFeil -> call.svar(Feilresponser.deserializeFeil)
                        FeilVedLukkSøknad.FritekstErnull -> call.svar(Feilresponser.fritesktErNull)
                        is FeilVedLukkSøknad.UgyldugInput -> call.svar(
                            BadRequest.errorJson(
                                it.ugyldigInput.tilUgyldigFeltMelding(),
                                UGYLDIG_FRITEKST_LUKK_SØKNAD,
                            ),
                        )
                    }
                }.map { request ->
                    lukkSøknadService.lagBrevutkast(
                        request,
                    ).let {
                        call.audit(
                            berørtBruker = it.first,
                            action = AuditLogEvent.Action.ACCESS,
                            // TODO jah: Det kan hende vi også finnes en søknadsbehandling (som også kan bli lukket), men vi mangler søknadsbehandlings id i denne konteksten.
                            behandlingId = søknadId,
                        )
                        call.respondBytes(it.second.getContent(), ContentType.Application.Pdf)
                    }
                }
            }
        }
    }
}

internal fun validerSøknadstypePathMotBody(
    typeFraPath: String,
    søknadsinnholdJson: SøknadsinnholdJson,
): Resultat? {
    val pathType = when (typeFraPath.lowercase()) {
        "alder" -> SøknadstypePath.ALDER
        "ufore", "uføre" -> SøknadstypePath.UFORE
        else -> return BadRequest.errorJson("Ukjent søknadstype i path", "ukjent_soknadstype_i_path")
    }

    val bodyType = when (søknadsinnholdJson) {
        is SøknadsinnholdAlderJson -> SøknadstypePath.ALDER
        is SøknadsinnholdUføreJson -> SøknadstypePath.UFORE
    }

    return if (pathType != bodyType) {
        BadRequest.errorJson(
            "Søknadstype i path matcher ikke body",
            "soknadstype_i_path_matcher_ikke_body",
        )
    } else {
        null
    }
}

private enum class SøknadstypePath {
    ALDER,
    UFORE,
}

internal const val UGYLDIG_SOKNADSINNHOLD_INPUT_CODE = "ugyldig_soknadsinnhold_input"
internal const val UGYLDIG_FRITEKST_LUKK_SØKNAD = "ugyldig_lukk_søknad_input"

internal fun List<UgyldigInput>.tilUgyldigInputResultat(
    message: String = "Ugyldig søknadsinnhold",
    code: String = UGYLDIG_SOKNADSINNHOLD_INPUT_CODE,
): Resultat {
    val errors = map {
        UgyldigInputValideringsfeil(
            felt = it.felt,
            begrunnelse = it.tilUgyldigFeltMelding(),
        )
    }

    return Resultat.json(
        httpCode = BadRequest,
        json = serialize(
            UgyldigInputValideringFeilResponse(
                message = message,
                code = code,
                errors = errors,
            ),
        ),
    )
}

fun KunneIkkeOppretteSøknad.tilResultat(type: String) = when (this) {
    KunneIkkeOppretteSøknad.FantIkkePerson -> Feilresponser.fantIkkePerson
    KunneIkkeOppretteSøknad.SøknadsinnsendingIkkeTillatt, KunneIkkeOppretteSøknad.FeilSakstype -> Forbidden.errorJson(
        "Innsending av type søknad $type, er ikke tillatt",
        "innsending_av_søknad_ikke_tillatt",
    )
}

private fun KunneIkkeLageSøknadinnhold.tilResultat() = when (this) {
    is KunneIkkeLageSøknadinnhold.FeilVedOpprettelseAvOppholdstillatelseWeb -> underliggendeFeil.tilResultat()
    is KunneIkkeLageSøknadinnhold.FeilVedOpprettelseAvBoforholdWeb -> underliggendeFeil.tilResultat()
    is KunneIkkeLageSøknadinnhold.FeilVedOpprettelseAvFormueWeb -> underliggendeFeil.tilResultat()
    is KunneIkkeLageSøknadinnhold.FeilVedOpprettelseAvEktefelleWeb -> underliggendeFeil.tilResultat()
    is KunneIkkeLageSøknadinnhold.FeilVedOpprettelseAvSøknadinnholdWeb -> underliggendeFeil.tilResultat()
    is KunneIkkeLageSøknadinnhold.UgyldigSøknadsinnholdInputWeb ->
        underliggendeFeil
            .map {
                UgyldigInput(
                    felt = it.felt,
                    begrunnelse = it.begrunnelse,
                )
            }
            .tilUgyldigInputResultat()
}

private fun FeilVedOpprettelseAvSøknadinnhold.tilResultat() = when (this) {
    is FeilVedOpprettelseAvSøknadinnhold.DataVedBoforholdOgEktefelleErInkonsekvent -> underliggendeFeil.tilResultat()
    is FeilVedOpprettelseAvSøknadinnhold.DataVedOpphodlstillatelseErInkonsekvent -> underliggendeFeil.tilResultat()
}

private fun FeilVedOpprettelseAvOppholdstillatelse.tilResultat() = when (this) {
    FeilVedOpprettelseAvOppholdstillatelse.FritekstForStatsborgerskapErIkkeUtfylt -> BadRequest.errorJson(
        "Forventet fritekst for statsborgerskap",
        "fritekst_for_statsborgerskap_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvOppholdstillatelse.OppholdstillatelseErIkkeUtfylt -> BadRequest.errorJson(
        "Forventet at oppholdstillatelse er valgt",
        "oppholdstillatelse_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvOppholdstillatelse.TypeOppholdstillatelseErIkkeUtfylt -> BadRequest.errorJson(
        "Forventet type oppholdstillatelse",
        "type_oppholdstillatelse_er_ikke_utfylt",
    )
}

private fun FeilVedOpprettelseAvBoforhold.tilResultat() = when (this) {
    FeilVedOpprettelseAvBoforhold.DelerBoligMedErIkkeUtfylt -> BadRequest.errorJson(
        "DelerBoligMed må være utfylt",
        "deler_bolig_med_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvBoforhold.EktefellePartnerSamboerMåVæreUtfylt -> BadRequest.errorJson(
        "EktefellePartnerSamboer må være utfylt",
        "ektefelle_partner_samboer_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvBoforhold.BeggeAdressegrunnerErUtfylt -> BadRequest.errorJson(
        "Kun én adressegrunn kan være utfylt",
        "kun_en_adressegrunn_kan_være_utfylt",
    )

    FeilVedOpprettelseAvBoforhold.InkonsekventInnleggelse -> BadRequest.errorJson(
        "Inkonsekvent data er sendt inn for institusjonsopphold",
        "inkonsekvent_innleggelse",
    )
}

private fun FeilVedOpprettelseAvFormue.tilResultat() = when (this) {
    FeilVedOpprettelseAvFormue.BoligensVerdiEllerBeskrivelseErIkkeUtfylt -> BadRequest.errorJson(
        "Boligens verdi/beskrivelse er ikke utfylt",
        "boligens_verdi_eller_beskrivelse_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvFormue.BorIBoligErIkkeUtfylt -> BadRequest.errorJson(
        "BorIBolig må være utfylt",
        "borIBolig_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvFormue.DepositumsbeløpetErIkkeutfylt -> BadRequest.errorJson(
        "Depositumsbeløpet er ikke utfylt",
        "depositumsbeløp_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvFormue.BoligIUtlandetLandErIkkeUtfylt -> BadRequest.errorJson(
        "Land for bolig i utlandet er ikke utfylt",
        "bolig_i_utlandet_land_er_ikke_utfylt",
    )

    FeilVedOpprettelseAvFormue.BoligIUtlandetFelterSkalIkkeVæreUtfylt -> BadRequest.errorJson(
        "Land, verdi og beskrivelse skal ikke være utfylt når det ikke er registrert bolig i utlandet",
        "bolig_i_utlandet_land_skal_ikke_være_utfylt",
    )

    FeilVedOpprettelseAvFormue.BoligIUtlandetVerdiEllerBeskrivelseErIkkeUtfylt -> BadRequest.errorJson(
        "Verdi eller beskrivelse av bolig i utlandet er ikke utfylt",
        "bolig_i_utlandet_verdi_eller_beskrivelse_er_ikke_utfylt",
    )
}

private fun FeilVedOpprettelseAvEktefelleJson.tilResultat() = when (this) {
    is FeilVedOpprettelseAvEktefelleJson.FeilVedOpprettelseAvFormueEktefelle -> underliggendeFeil.tilResultat()
}

private fun FeilVedValideringAvBoforholdOgEktefelle.tilResultat() = when (this) {
    FeilVedValideringAvBoforholdOgEktefelle.EktefelleErIkkeutfylt -> BadRequest.errorJson(
        "Det er registrert at søker har EPS, men ingen data for EPS er registrert",
        "ektefelle_er_ikke_utfylt",
    )
}

private fun FeilVedValideringAvOppholdstillatelseOgOppholdstillatelseAlder.tilResultat() = when (this) {
    FeilVedValideringAvOppholdstillatelseOgOppholdstillatelseAlder.EøsBorgerErIkkeutfylt -> BadRequest.errorJson(
        "Eøs-borger er ikke utfylt",
        "eøs_borger_er_ikke_utfylt",
    )

    FeilVedValideringAvOppholdstillatelseOgOppholdstillatelseAlder.FamiliegjenforeningErIkkeutfylt -> BadRequest.errorJson(
        "Familiegjenforening er ikke utfylt",
        "familiegjenforening_er_ikke_utfylt",
    )
}

internal fun KunneIkkeAvslåSøknad.tilResultat(): Resultat = when (this) {
    is KunneIkkeAvslåSøknad.KunneIkkeOppretteSøknadsbehandling -> this.underliggendeFeil.tilResultat()
    is KunneIkkeAvslåSøknad.KunneIkkeIverksetteSøknadsbehandling -> this.underliggendeFeil.tilResultat()
    is KunneIkkeAvslåSøknad.Attesteringsfeil -> this.feil.tilResultat()
    is KunneIkkeAvslåSøknad.Periodefeil -> this.underliggende.tilResultat()
    KunneIkkeAvslåSøknad.ManglerSaksbehandler -> behandlingMåHaSaksebehandler
    is KunneIkkeAvslåSøknad.FantIkkeAdresseTilBruker -> Feilresponser.fantIkkeAdresse
}
