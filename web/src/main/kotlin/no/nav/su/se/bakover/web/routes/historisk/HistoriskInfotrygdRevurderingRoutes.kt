package no.nav.su.se.bakover.web.routes.historisk

import arrow.core.Either
import arrow.core.left
import arrow.core.merge
import arrow.core.raise.either
import arrow.core.right
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.su.se.bakover.common.audit.AuditLogEvent
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.infrastructure.PeriodeJson
import no.nav.su.se.bakover.common.infrastructure.PeriodeJson.Companion.toJson
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.audit
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.sikkerlogg
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withVedtakId
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregningsgrunnlagForMåned
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdForhåndsvarsel
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdFradragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdManueltOpphør
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdMånedskilde
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksbrevvalg
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeOppretteHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.brev.KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringsrespons
import no.nav.su.se.bakover.service.historisk.SupstonadHistoriskService
import no.nav.su.se.bakover.service.historisk.revurdering.BeregnHistoriskInfotrygdRevurderingCommand
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdBeregningResultat
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService.HistoriskInfotrygdMånedsgrunnlag
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService.HistoriskInfotrygdMånedsgrunnlagForMåned
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeBeregneHistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeEndreHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeIverksetteHistoriskRevurdering
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeLageHistoriskInfotrygdForhåndsvarsel
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeOppretteHistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
import no.nav.su.se.bakover.service.historisk.revurdering.KunneIkkeSimulereHistoriskRevurderingService
import no.nav.su.se.bakover.service.historisk.revurdering.OpprettHistoriskInfotrygdRevurderingCommand
import no.nav.su.se.bakover.web.inputvalidation.withValidertBody
import no.nav.su.se.bakover.web.routes.person.tilResultat
import no.nav.su.se.bakover.web.routes.vedtak.VedtakTypeJson
import org.slf4j.LoggerFactory
import person.domain.PersonService
import satser.domain.historisk.HistoriskInfotrygdSatskategori
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.util.UUID

internal data class OpprettHistoriskInfotrygdRevurderingRequest(
    val fnr: Fnr,
    val periode: PeriodeJson,
)

internal data class HistoriskInfotrygdRevurderingOversiktRequest(
    val fnr: Fnr,
)

internal data class HistoriskInfotrygdRevurderingResponse(
    val id: UUID,
    val sakId: UUID,
    val periode: PeriodeJson,
    val status: String,
    val saksbehandler: String,
    val avslutningsbegrunnelse: String?,
    val vedtaksbrevvalg: String,
    val vedtaksbrevFritekst: String?,
    val forhåndsvarsel: HistoriskInfotrygdForhåndsvarselResponse,
    val sperregrunnerForAttestering: List<String>,
    val simulering: HistoriskSimuleringResponse?,
    val opprettet: String,
    val oppdatert: String,
)

internal data class HistoriskInfotrygdRevurderingOversiktResponse(
    val id: UUID,
    val sakId: UUID,
    val periode: PeriodeJson,
    val status: String,
    val saksbehandler: String,
    val avslutningsbegrunnelse: String?,
    val opprettet: String,
    val oppdatert: String,
    val vedtak: HistoriskInfotrygdVedtakReferanseResponse?,
)

internal data class HistoriskInfotrygdVedtakReferanseResponse(
    val id: UUID,
    val iverksatt: String,
    val type: String,
)

internal data class HistoriskSimuleringResponse(
    val simuleringsperiode: PeriodeJson,
    val simulert: String,
    val resultat: HistoriskSimuleringsrespons.Beregning,
    val infomelding: String?,
    val beregnedeMånedsbeløp: List<HistoriskSimulertMånedsbeløpResponse>,
)

internal data class HistoriskSimulertMånedsbeløpResponse(
    val måned: String,
    val gammeltBeløp: BigDecimal,
    val nyttBeløp: BigDecimal,
    val differanse: BigDecimal,
)

internal data class BegrunnelseRequest(
    val begrunnelse: String,
)

internal data class HistoriskInfotrygdForhåndsvarselRequest(
    val fritekst: String,
)

internal data class HistoriskInfotrygdForhåndsvarselResponse(
    val status: String,
    val fritekst: String?,
    val tidspunkt: String?,
    val erUtdatert: Boolean,
)

internal data class BeregnHistoriskInfotrygdRevurderingRequest(
    val måneder: List<HistoriskInfotrygdBeregningsgrunnlagForMånedRequest>,
)

internal data class HistoriskInfotrygdBeregningsgrunnlagForMånedRequest(
    val måned: String,
    val fradrag: List<HistoriskInfotrygdFradragForMånedRequest>,
    val manueltOpphør: HistoriskInfotrygdManueltOpphørRequest?,
    val bosituasjon: HistoriskInfotrygdRevurderingsbosituasjon,
)

internal data class HistoriskInfotrygdManueltOpphørRequest(
    val opphørsgrunn: Opphørsgrunn,
)

internal data class HistoriskInfotrygdFradragForMånedRequest(
    val type: String,
    val beskrivelse: String?,
    val månedsbeløp: Double,
    val utenlandskInntekt: HistoriskInfotrygdUtenlandskInntektRequest?,
    val tilhører: FradragTilhører,
)

internal data class HistoriskInfotrygdUtenlandskInntektRequest(
    val beløpIUtenlandskValuta: Int,
    val valuta: String,
    val kurs: Double,
)

internal data class HistoriskInfotrygdBeregningResponse(
    val behandling: HistoriskInfotrygdRevurderingResponse,
    val økonomiskRetning: String,
    val måneder: List<HistoriskInfotrygdBeregningForMånedResponse>,
)

internal data class HistoriskInfotrygdBeregningForMånedResponse(
    val måned: String,
    val satskategori: HistoriskInfotrygdSatskategori?,
    val bosituasjon: HistoriskInfotrygdRevurderingsbosituasjon,
    val sats: BigDecimal,
    val epsFribeløp: BigDecimal,
    val epsFradrag: BigDecimal,
    val sumFradrag: BigDecimal,
    val fradrag: List<HistoriskInfotrygdFradragForMånedResponse>,
    val manueltOpphør: HistoriskInfotrygdManueltOpphørResponse?,
    val gammeltBeløp: BigDecimal,
    val nyttBeløp: BigDecimal,
    val differanse: BigDecimal,
    val nyttResultat: String,
    val opphørsgrunn: String?,
)

internal data class HistoriskInfotrygdManueltOpphørResponse(
    val opphørsgrunn: Opphørsgrunn,
)

internal data class HistoriskInfotrygdFradragForMånedResponse(
    val type: String,
    val beskrivelse: String?,
    val månedsbeløp: Double,
    val utenlandskInntekt: HistoriskInfotrygdUtenlandskInntektRequest?,
    val tilhører: FradragTilhører,
)

internal data class HistoriskInfotrygdMånedsgrunnlagResponse(
    val revurderingId: UUID,
    val vedtaksgrunnlagSomRevurderes: List<HistoriskInfotrygdMånedsgrunnlagForMånedResponse>,
    val lagretBeregningINåværendeRevurdering: HistoriskInfotrygdLagretBeregningResponse?,
)

internal data class HistoriskInfotrygdLagretBeregningResponse(
    val økonomiskRetning: String,
    val måneder: List<HistoriskInfotrygdBeregningForMånedResponse>,
)

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "resultat")
@JsonSubTypes(
    JsonSubTypes.Type(value = HistoriskInfotrygdMånedsgrunnlagForMånedResponse.Ytelse::class, name = "YTELSE"),
    JsonSubTypes.Type(value = HistoriskInfotrygdMånedsgrunnlagForMånedResponse.IngenYtelse::class, name = "INGEN_YTELSE"),
)
internal sealed interface HistoriskInfotrygdMånedsgrunnlagForMånedResponse {
    val måned: String

    data class Ytelse(
        override val måned: String,
        val stønadsstart: LocalDate?,
        val opprinneligStønadId: Long,
        val opprinneligVedtakId: Long,
        val oppdragId: String?,
        val kilde: HistoriskInfotrygdYtelseskildeResponse,
        val sats: BigDecimal,
        val samletFradrag: BigDecimal,
        val ytelsesbeløp: BigDecimal,
        val foreslåttBosituasjon: HistoriskInfotrygdRevurderingsbosituasjon?,
        val foreslåttSatskategori: String?,
        val kreverKontrollAvHistoriskForsørgingstillegg: Boolean,
    ) : HistoriskInfotrygdMånedsgrunnlagForMånedResponse

    data class IngenYtelse(
        override val måned: String,
        val opprinneligStønadId: Long?,
        val opprinneligVedtakId: Long?,
        val oppdragId: String?,
        val kilde: HistoriskInfotrygdVedtakskildeResponse,
    ) : HistoriskInfotrygdMånedsgrunnlagForMånedResponse
}

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes(
    JsonSubTypes.Type(value = HistoriskInfotrygdYtelseskildeResponse.Infotrygd::class, name = "INFOTRYGD"),
    JsonSubTypes.Type(
        value = HistoriskInfotrygdYtelseskildeResponse.Suapp::class,
        name = "HISTORISK_REVURDERINGSVEDTAK_I_SUAPP",
    ),
)
internal sealed interface HistoriskInfotrygdYtelseskildeResponse {
    data class Infotrygd(
        val projeksjonId: UUID,
        val fradragskoder: List<String>,
    ) : HistoriskInfotrygdYtelseskildeResponse

    data class Suapp(
        val vedtakId: UUID,
        val fradrag: List<HistoriskInfotrygdFradragForMånedResponse>,
    ) : HistoriskInfotrygdYtelseskildeResponse
}

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes(
    JsonSubTypes.Type(value = HistoriskInfotrygdVedtakskildeResponse.Infotrygd::class, name = "INFOTRYGD"),
    JsonSubTypes.Type(
        value = HistoriskInfotrygdVedtakskildeResponse.Suapp::class,
        name = "HISTORISK_REVURDERINGSVEDTAK_I_SUAPP",
    ),
)
internal sealed interface HistoriskInfotrygdVedtakskildeResponse {
    data class Infotrygd(val projeksjonId: UUID) : HistoriskInfotrygdVedtakskildeResponse
    data class Suapp(val vedtakId: UUID) : HistoriskInfotrygdVedtakskildeResponse
}

internal data class OppdaterHistoriskInfotrygdVedtaksbrevRequest(
    val valg: HistoriskInfotrygdVedtaksbrevvalgRequest,
    val fritekst: String?,
)

internal enum class HistoriskInfotrygdVedtaksbrevvalgRequest {
    SEND,
    IKKE_SEND,
}

internal data class OverlappendeHistoriskInfotrygdRevurderingResponse(
    val message: String,
    val code: String,
    val eksisterendeRevurderingId: UUID,
    val sakId: UUID,
)

internal fun Route.historiskInfotrygdRevurderingRoutes(
    service: HistoriskInfotrygdRevurderingService,
    supstonadHistoriskService: SupstonadHistoriskService,
    personService: PersonService,
    miljø: ApplicationConfig.RuntimeEnvironment,
    iverksettelseAktiv: Boolean = false,
) {
    val log = LoggerFactory.getLogger(this::class.java)

    fun sjekkTilgangTilHistoriskRevurdering(fnr: Fnr) =
        sjekkTilgangTilHistoriskPerson(
            fnr = fnr,
            supstonadHistoriskService = supstonadHistoriskService,
            personService = personService,
            miljø = miljø,
        )

    get("$HISTORISK_ALDERSSAK_PATH/vedtak/{vedtakId}/oppsummering") {
        authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
            call.withVedtakId { id ->
                val (sakInfo, vedtak) = service.hentVedtaksoppsummeringMedSakInfo(HistoriskInfotrygdRevurderingsvedtakId(id))
                    ?: return@withVedtakId call.svar(Feilresponser.fantIkkeVedtak)

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, vedtak.revurderingId.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, vedtak.revurderingId.value)
                        call.svar(Resultat.json(HttpStatusCode.OK, serialize(vedtak.toResponse())))
                    },
                )
            }
        }
    }

    route("$HISTORISK_ALDERSSAK_PATH/revurderinger") {
        post {
            authorize(Brukerrolle.Saksbehandler) {
                call.withValidertBody<OpprettHistoriskInfotrygdRevurderingRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(
                            fnr = body.fnr,
                        )
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(body.fnr, AuditLogEvent.Action.SEARCH, null)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val revurdering = service.opprett(
                            OpprettHistoriskInfotrygdRevurderingCommand(
                                fnr = body.fnr,
                                periode = body.periode.toPeriode(),
                                saksbehandler = NavIdentBruker.Saksbehandler(call.suUserContext.navIdent),
                            ),
                        )
                            .mapLeft { kunneIkkeOppretteRevurdering ->
                                call.audit(body.fnr, AuditLogEvent.Action.ACCESS, null)
                                kunneIkkeOppretteRevurdering.tilResultat()
                            }
                            .bind()

                        call.audit(
                            body.fnr,
                            AuditLogEvent.Action.UPDATE,
                            revurdering.id.value,
                        )
                        Resultat.json(
                            HttpStatusCode.Created,
                            serialize(revurdering.toResponse()),
                        )
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }
        post("/oversikt") {
            authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
                call.withValidertBody<HistoriskInfotrygdRevurderingOversiktRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(
                            fnr = body.fnr,
                        )
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(body.fnr, AuditLogEvent.Action.SEARCH, null)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val behandlinger = service.hentForPerson(body.fnr)
                        call.audit(body.fnr, AuditLogEvent.Action.ACCESS, null)
                        Resultat.json(
                            HttpStatusCode.OK,
                            serialize(behandlinger.map { behandling -> behandling.toOversiktResponse() }),
                        )
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        get("/{revurderingId}") {
            authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, revurdering.id.value)
                        call.svar(Resultat.json(HttpStatusCode.OK, serialize(revurdering.toResponse())))
                    },
                )
            }
        }

        post("/{revurderingId}/vedtaksbrev") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<OppdaterHistoriskInfotrygdVedtaksbrevRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val valg = when (body.valg) {
                            HistoriskInfotrygdVedtaksbrevvalgRequest.SEND ->
                                HistoriskInfotrygdVedtaksbrevvalg.SEND
                            HistoriskInfotrygdVedtaksbrevvalgRequest.IKKE_SEND ->
                                HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND
                        }
                        val oppdatert = service.oppdaterVedtaksbrev(
                            id = id,
                            valg = valg,
                            fritekst = body.fritekst,
                            saksbehandler = call.suUserContext.saksbehandler,
                        )
                            .mapLeft { kunneIkkeEndreRevurdering -> kunneIkkeEndreRevurdering.tilResultat() }
                            .bind()

                        call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                        Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse()))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        get("/{revurderingId}/vedtaksbrevutkast") {
            authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        service.lagVedtaksbrevutkast(id).fold(
                            ifLeft = { call.svar(it.tilResultat()) },
                            ifRight = {
                                call.sikkerlogg(
                                    "Laget vedtaksbrevutkast for historisk Infotrygd-revurdering ${id.value}",
                                )
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, revurdering.id.value)
                                call.respondBytes(it.getContent(), ContentType.Application.Pdf)
                            },
                        )
                    },
                )
            }
        }
        post("/{revurderingId}/simuler") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())
                either {
                    sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).mapLeft {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                        it.tilResultat()
                    }.bind()
                    val oppdatert = service.simuler(id, call.suUserContext.saksbehandler)
                        .mapLeft {
                            call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, eksisterende.id.value)
                            it.tilResultat()
                        }.bind()
                    call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                    Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse()))
                }.merge().let { call.svar(it) }
            }
        }

        post("/{revurderingId}/send-til-attestering") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        service.sendTilAttestering(id, call.suUserContext.saksbehandler).fold(
                            ifLeft = { call.svar(it.tilResultat()) },
                            ifRight = { oppdatert ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                                call.svar(Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse())))
                            },
                        )
                    },
                )
            }
        }

        get("/{revurderingId}/maanedsgrunnlag") {
            authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        val grunnlag = service.hentMånedsgrunnlag(id)
                        if (grunnlag == null) {
                            call.svar(fantIkkeRevurdering())
                        } else {
                            call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, revurdering.id.value)
                            call.svar(
                                Resultat.json(HttpStatusCode.OK, serialize(grunnlag.toResponse())),
                            )
                        }
                    },
                )
            }
        }

        post("/{revurderingId}/beregning") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<BeregnHistoriskInfotrygdRevurderingRequest>(log) { body ->
                    either {
                        val command = body.toCommand()
                            .mapLeft { ugyldigBeregningsgrunnlag ->
                                HttpStatusCode.BadRequest.errorJson(
                                    message = ugyldigBeregningsgrunnlag,
                                    code = "ugyldig_historisk_infotrygd_beregningsgrunnlag",
                                )
                            }
                            .bind()

                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val resultat = service.beregn(
                            id = id,
                            command = command,
                            saksbehandler = call.suUserContext.saksbehandler,
                        )
                            .mapLeft { kunneIkkeBeregne -> kunneIkkeBeregne.tilResultat() }
                            .bind()

                        val oppdatert = requireNotNull(resultat.revurdering)
                        call.audit(
                            sakInfo.fnr,
                            AuditLogEvent.Action.UPDATE,
                            oppdatert.id.value,
                        )
                        Resultat.json(HttpStatusCode.OK, serialize(resultat.toResponse()))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        post("/{revurderingId}/forhandsvarsel/utkast") {
            authorize(Brukerrolle.Saksbehandler, Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<HistoriskInfotrygdForhåndsvarselRequest>(log) { body ->
                    // Svaret ved suksess er en PDF og ikke et Resultat, derfor fold i stedet for merge.
                    either {
                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val pdf = service.lagForhåndsvarselutkast(
                            id = id,
                            fritekst = body.fritekst,
                            saksbehandler = revurdering.saksbehandler,
                        )
                            .mapLeft { kunneIkkeLageForhåndsvarsel -> kunneIkkeLageForhåndsvarsel.tilResultat() }
                            .bind()

                        call.audit(sakInfo.fnr, AuditLogEvent.Action.ACCESS, revurdering.id.value)
                        pdf
                    }.fold(
                        ifLeft = { resultat -> call.svar(resultat) },
                        ifRight = { forhåndsvarselutkast ->
                            call.respondBytes(forhåndsvarselutkast.getContent(), ContentType.Application.Pdf)
                        },
                    )
                }
            }
        }

        post("/{revurderingId}/forhandsvarsel/send") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<HistoriskInfotrygdForhåndsvarselRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val oppdatert = service.sendForhåndsvarsel(
                            id = id,
                            fritekst = body.fritekst,
                            saksbehandler = call.suUserContext.saksbehandler,
                        )
                            .mapLeft { kunneIkkeSendeForhåndsvarsel -> kunneIkkeSendeForhåndsvarsel.tilResultat() }
                            .bind()

                        call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                        Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse()))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        post("/{revurderingId}/forhandsvarsel/ikke-send") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        service.velgÅIkkeSendeForhåndsvarsel(
                            id = id,
                            saksbehandler = call.suUserContext.saksbehandler,
                        ).fold(
                            ifLeft = { call.svar(it.tilResultat()) },
                            ifRight = {
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, it.id.value)
                                call.svar(Resultat.json(HttpStatusCode.OK, serialize(it.toResponse())))
                            },
                        )
                    },
                )
            }
        }
        post("/{revurderingId}/underkjenn") {
            authorize(Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<BegrunnelseRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val oppdatert = service.underkjenn(
                            id = id,
                            attestant = call.suUserContext.attestant,
                            begrunnelse = body.begrunnelse,
                        )
                            .mapLeft { kunneIkkeEndreRevurdering -> kunneIkkeEndreRevurdering.tilResultat() }
                            .bind()

                        call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                        Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse()))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        post("/{revurderingId}/avslutt") {
            authorize(Brukerrolle.Saksbehandler) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, eksisterende) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                call.withValidertBody<BegrunnelseRequest>(log) { body ->
                    either {
                        sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr)
                            .mapLeft { kunneIkkeHentePerson ->
                                call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, eksisterende.id.value)
                                kunneIkkeHentePerson.tilResultat()
                            }
                            .bind()

                        val oppdatert = service.avslutt(
                            id = id,
                            saksbehandler = call.suUserContext.saksbehandler,
                            begrunnelse = body.begrunnelse,
                        )
                            .mapLeft { kunneIkkeEndreRevurdering -> kunneIkkeEndreRevurdering.tilResultat() }
                            .bind()

                        call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, oppdatert.id.value)
                        Resultat.json(HttpStatusCode.OK, serialize(oppdatert.toResponse()))
                    }
                        .merge()
                        .let { resultat -> call.svar(resultat) }
                }
            }
        }

        post("/{revurderingId}/iverksett") {
            authorize(Brukerrolle.Attestant) {
                val id = call.parameters["revurderingId"].tilRevurderingId()
                    ?: return@authorize call.svar(ugyldigRevurderingId())
                val (sakInfo, revurdering) = service.hentMedSakInfo(id)
                    ?: return@authorize call.svar(fantIkkeRevurdering())

                sjekkTilgangTilHistoriskRevurdering(sakInfo.fnr).fold(
                    ifLeft = {
                        call.audit(sakInfo.fnr, AuditLogEvent.Action.SEARCH, revurdering.id.value)
                        call.svar(it.tilResultat())
                    },
                    ifRight = {
                        if (!iverksettelseAktiv) {
                            call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, revurdering.id.value)
                            call.svar(
                                HttpStatusCode.Conflict.errorJson(
                                    message = "Historisk iverksettelse er ikke aktiv i dette miljøet",
                                    code = "historisk_infotrygd_utbetalingsdesign_ikke_avklart",
                                ),
                            )
                        } else {
                            service.iverksett(id, call.suUserContext.attestant).fold(
                                ifLeft = { call.svar(it.tilResultat()) },
                                ifRight = {
                                    call.audit(sakInfo.fnr, AuditLogEvent.Action.UPDATE, it.id.value)
                                    call.svar(Resultat.json(HttpStatusCode.OK, serialize(it.toResponse())))
                                },
                            )
                        }
                    },
                )
            }
        }
    }
}

private fun KunneIkkeIverksetteHistoriskRevurdering.tilResultat(): Resultat = when (this) {
    KunneIkkeIverksetteHistoriskRevurdering.FantIkkeBehandling -> fantIkkeRevurdering()
    KunneIkkeIverksetteHistoriskRevurdering.UgyldigTilstand ->
        HttpStatusCode.Conflict.errorJson("Behandlingen er ikke klar for iverksettelse", "historisk_iverksettelse_ugyldig_tilstand")
    KunneIkkeIverksetteHistoriskRevurdering.IkkeStøttet ->
        HttpStatusCode.Conflict.errorJson(
            "Iverksettelse støtter rent opphør eller fortsatt ytelse i hele perioden, på saker uten tidligere oppdrag fra appen",
            "historisk_iverksettelse_ikke_stottet",
        )
    KunneIkkeIverksetteHistoriskRevurdering.EndretGrunnlag ->
        HttpStatusCode.Conflict.errorJson("Grunnlaget endret seg før iverksettelse", "historisk_iverksettelse_endret_grunnlag")
    KunneIkkeIverksetteHistoriskRevurdering.KontrollsimuleringAvviker ->
        HttpStatusCode.Conflict.errorJson("Kontrollsimuleringen avviker", "historisk_iverksettelse_kontrollsimulering_avviker")
    is KunneIkkeIverksetteHistoriskRevurdering.SimuleringFeilet ->
        HttpStatusCode.BadGateway.errorJson("Kunne ikke kontrollsimulere", "historisk_iverksettelse_kontrollsimulering_feilet")
    KunneIkkeIverksetteHistoriskRevurdering.SendingFeilet ->
        HttpStatusCode.BadGateway.errorJson("Kunne ikke sende oppdraget", "historisk_iverksettelse_sending_feilet")
}

internal fun HistoriskInfotrygdRevurderingOversiktsrad.toOversiktResponse() = HistoriskInfotrygdRevurderingOversiktResponse(
    id = id.value,
    sakId = sakId,
    periode = periode.toJson(),
    status = status.name,
    saksbehandler = saksbehandler.navIdent,
    avslutningsbegrunnelse = avslutningsbegrunnelse,
    opprettet = opprettet.toString(),
    oppdatert = oppdatert.toString(),
    vedtak = vedtak?.let {
        HistoriskInfotrygdVedtakReferanseResponse(
            id = it.id.value,
            iverksatt = it.iverksatt.toString(),
            type = it.beregningsutfall.tilVedtakstype().toString(),
        )
    },
)

internal fun Beregningsutfall.tilVedtakstype(): VedtakTypeJson = when (this) {
    Beregningsutfall.YTELSE -> VedtakTypeJson.ENDRING
    Beregningsutfall.OPPHØR -> VedtakTypeJson.OPPHØR
}

internal fun HistoriskInfotrygdRevurdering.toResponse() = HistoriskInfotrygdRevurderingResponse(
    id = id.value,
    sakId = sakId,
    periode = periode.toJson(),
    status = status.name,
    saksbehandler = saksbehandler.navIdent,
    avslutningsbegrunnelse = avslutningsbegrunnelse,
    vedtaksbrevvalg = vedtaksbrevvalg.toResponseverdi(),
    vedtaksbrevFritekst = vedtaksbrevFritekst,
    forhåndsvarsel = forhåndsvarsel.toResponse(),
    sperregrunnerForAttestering = sperregrunnerForAttestering(),
    simulering = simulering?.let {
        HistoriskSimuleringResponse(
            simuleringsperiode = it.simuleringsperiode.toJson(),
            simulert = it.simulert.toString(),
            resultat = requireNotNull(it.respons.beregning),
            infomelding = it.respons.infomelding,
            beregnedeMånedsbeløp = it.beregnedeMånedsbeløp().map { beløp ->
                HistoriskSimulertMånedsbeløpResponse(
                    måned = beløp.måned.toString(),
                    gammeltBeløp = beløp.gammeltBeløp,
                    nyttBeløp = beløp.nyttBeløp,
                    differanse = beløp.differanse,
                )
            },
        )
    },
    opprettet = opprettet.toString(),
    oppdatert = oppdatert.toString(),
)

private fun HistoriskInfotrygdRevurdering.sperregrunnerForAttestering(): List<String> = buildList {
    val gjeldendeBeregning = beregning
    if (gjeldendeBeregning == null) add("MANGLER_BEREGNING")
    if (gjeldendeBeregning != null && gjeldendeBeregning.månedsresultater.keys.toList() != periode.måneder()) {
        add("BEREGNING_DEKKER_IKKE_HELE_PERIODEN")
    }
    if (!forhåndsvarsel.erGyldig()) add("MANGLER_GYLDIG_FORHANDSVARSEL")
    if (vedtaksbrevvalg == HistoriskInfotrygdVedtaksbrevvalg.IKKE_VALGT) {
        add("MANGLER_VEDTAKSBREVVALG")
    }
    if (
        vedtaksbrevvalg == HistoriskInfotrygdVedtaksbrevvalg.SEND &&
        vedtaksbrevFritekst.isNullOrBlank()
    ) {
        add("MANGLER_FRITEKST_TIL_VEDTAKSBREV")
    }
    if (!harGyldigSimulering()) add("MANGLER_SIMULERING")
}

private fun HistoriskInfotrygdForhåndsvarsel.toResponse(): HistoriskInfotrygdForhåndsvarselResponse = when (this) {
    HistoriskInfotrygdForhåndsvarsel.IkkeValgt ->
        HistoriskInfotrygdForhåndsvarselResponse(
            status = "IKKE_VALGT",
            fritekst = null,
            tidspunkt = null,
            erUtdatert = false,
        )
    is HistoriskInfotrygdForhåndsvarsel.IkkeSendt ->
        HistoriskInfotrygdForhåndsvarselResponse(
            status = "IKKE_SENDT",
            fritekst = null,
            tidspunkt = vurdert.toString(),
            erUtdatert = utdatert,
        )
    is HistoriskInfotrygdForhåndsvarsel.Sendt ->
        HistoriskInfotrygdForhåndsvarselResponse(
            status = "SENDT",
            fritekst = fritekst,
            tidspunkt = sendt.toString(),
            erUtdatert = utdatert,
        )
}

internal fun HistoriskInfotrygdMånedsgrunnlag.toResponse() =
    HistoriskInfotrygdMånedsgrunnlagResponse(
        revurderingId = revurdering.id.value,
        vedtaksgrunnlagSomRevurderes = vedtaksgrunnlagSomRevurderes.map { it.toResponse() },
        lagretBeregningINåværendeRevurdering = lagretBeregningResponse(),
    )

private fun HistoriskInfotrygdMånedsgrunnlag.lagretBeregningResponse(): HistoriskInfotrygdLagretBeregningResponse? {
    val beregning = revurdering.beregning ?: return null
    val gammeltBeløp = vedtaksgrunnlagSomRevurderes.associate { måned ->
        måned.måned to when (måned) {
            is HistoriskInfotrygdMånedsgrunnlagForMåned.Ytelse -> måned.ytelsesbeløp
            is HistoriskInfotrygdMånedsgrunnlagForMåned.IngenYtelse -> BigDecimal.ZERO
        }
    }
    val resultater = beregning.månedsresultater.map { (måned, resultat) ->
        val nyttBeløp = when (resultat) {
            is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse ->
                resultat.beløp
            is HistoriskInfotrygdRevurdertMånedsresultat.Opphør ->
                BigDecimal.ZERO
        }
        val gammelt = gammeltBeløp.getValue(måned)
        HistoriskInfotrygdBeregningForMånedResponse(
            måned = måned.toString(),
            satskategori = resultat.bosituasjon.historiskSatskategori(),
            bosituasjon = resultat.bosituasjon,
            sats = resultat.sats,
            epsFribeløp = resultat.epsFribeløp,
            epsFradrag = resultat.epsFradrag,
            sumFradrag = resultat.sumFradrag,
            fradrag = resultat.fradrag().map { it.toResponse() },
            manueltOpphør = resultat.manueltOpphør(),
            gammeltBeløp = gammelt,
            nyttBeløp = nyttBeløp,
            differanse = nyttBeløp - gammelt,
            nyttResultat = when (resultat) {
                is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse ->
                    "YTELSE"
                is HistoriskInfotrygdRevurdertMånedsresultat.Opphør ->
                    "OPPHØR"
            },
            opphørsgrunn =
            (resultat as? HistoriskInfotrygdRevurdertMånedsresultat.Opphør)
                ?.opphørsgrunn
                ?.name,
        )
    }
    val harEtterbetaling = resultater.any { it.differanse.signum() > 0 }
    val harFeilutbetaling = resultater.any { it.differanse.signum() < 0 }
    return HistoriskInfotrygdLagretBeregningResponse(
        økonomiskRetning = when {
            harEtterbetaling -> "ETTERBETALING"
            harFeilutbetaling -> "FEILUTBETALING"
            else -> "INGEN_ENDRING"
        },
        måneder = resultater,
    )
}

private fun HistoriskInfotrygdRevurdertMånedsresultat.fradrag(): List<FradragForMåned> =
    when (this) {
        is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> fradrag
        is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> fradrag
    }

private fun HistoriskInfotrygdRevurdertMånedsresultat.manueltOpphør(): HistoriskInfotrygdManueltOpphørResponse? =
    (this as? HistoriskInfotrygdRevurdertMånedsresultat.Opphør)
        ?.takeIf { it.manueltOpphør }
        ?.let {
            HistoriskInfotrygdManueltOpphørResponse(
                opphørsgrunn = it.opphørsgrunn,
            )
        }

internal fun FradragForMåned.toResponse() =
    HistoriskInfotrygdFradragForMånedResponse(
        type = fradragstype.kategori.name,
        beskrivelse = (fradragstype as? Fradragstype.Annet)?.beskrivelse,
        månedsbeløp = månedsbeløp,
        utenlandskInntekt = utenlandskInntekt?.let {
            HistoriskInfotrygdUtenlandskInntektRequest(
                beløpIUtenlandskValuta = it.beløpIUtenlandskValuta,
                valuta = it.valuta,
                kurs = it.kurs,
            )
        },
        tilhører = tilhører,
    )

private fun HistoriskInfotrygdMånedsgrunnlagForMåned.toResponse() = when (this) {
    is HistoriskInfotrygdMånedsgrunnlagForMåned.Ytelse ->
        HistoriskInfotrygdMånedsgrunnlagForMånedResponse.Ytelse(
            måned = måned.toString(),
            stønadsstart = stønadsstart,
            opprinneligStønadId = opprinneligStønadId,
            opprinneligVedtakId = opprinneligVedtakId,
            oppdragId = oppdragId,
            kilde = ytelseskildeResponse(),
            sats = sats,
            samletFradrag = samletFradrag,
            ytelsesbeløp = ytelsesbeløp,
            foreslåttBosituasjon = foreslåttBosituasjon,
            foreslåttSatskategori = foreslåttSatskategori,
            kreverKontrollAvHistoriskForsørgingstillegg =
            kreverKontrollAvHistoriskForsørgingstillegg,
        )
    is HistoriskInfotrygdMånedsgrunnlagForMåned.IngenYtelse ->
        HistoriskInfotrygdMånedsgrunnlagForMånedResponse.IngenYtelse(
            måned = måned.toString(),
            opprinneligStønadId = opprinneligStønadId,
            opprinneligVedtakId = opprinneligVedtakId,
            oppdragId = oppdragId,
            kilde = when (val kilde = kilde) {
                is HistoriskInfotrygdMånedskilde.OriginalProjeksjon ->
                    HistoriskInfotrygdVedtakskildeResponse.Infotrygd(kilde.projeksjonId)
                is HistoriskInfotrygdMånedskilde.Revurderingsvedtak ->
                    HistoriskInfotrygdVedtakskildeResponse.Suapp(kilde.vedtakId.value)
            },
        )
}

private fun HistoriskInfotrygdMånedsgrunnlagForMåned.Ytelse.ytelseskildeResponse(): HistoriskInfotrygdYtelseskildeResponse = when (val kilde = kilde) {
    is HistoriskInfotrygdMånedskilde.OriginalProjeksjon -> {
        val grunnlag = fradragsgrunnlag
        require(grunnlag is HistoriskInfotrygdFradragsgrunnlag.OriginaleKoder) {
            "Infotrygd-grunnlag må ha originale fradragskoder"
        }
        HistoriskInfotrygdYtelseskildeResponse.Infotrygd(kilde.projeksjonId, grunnlag.koder)
    }
    is HistoriskInfotrygdMånedskilde.Revurderingsvedtak -> {
        val grunnlag = fradragsgrunnlag
        require(grunnlag is HistoriskInfotrygdFradragsgrunnlag.RevurderteFradrag) {
            "SU-appvedtak må ha strukturerte fradrag"
        }
        HistoriskInfotrygdYtelseskildeResponse.Suapp(
            vedtakId = kilde.vedtakId.value,
            fradrag = grunnlag.fradrag.map { it.toResponse() },
        )
    }
}

private fun BeregnHistoriskInfotrygdRevurderingRequest.toCommand(): Either<String, BeregnHistoriskInfotrygdRevurderingCommand> {
    val grunnlag = måneder.map { månedsgrunnlag ->
        val måned = try {
            Måned.fra(YearMonth.parse(månedsgrunnlag.måned))
        } catch (_: DateTimeParseException) {
            return "Ugyldig måned: ${månedsgrunnlag.måned}".left()
        }
        val fradrag = månedsgrunnlag.fradrag.map { request ->
            val fradragstype = Fradragstype.tryParse(request.type, request.beskrivelse).fold(
                ifLeft = { return "Ugyldig fradragstype: ${request.type}".left() },
                ifRight = { it },
            )
            if (fradragstype.erSystemtype()) {
                return "Fradragstypen ${request.type} kan ikke velges manuelt".left()
            }
            val utenlandskInntekt = request.utenlandskInntekt?.let {
                UtenlandskInntekt.tryCreate(
                    beløpIUtenlandskValuta = it.beløpIUtenlandskValuta,
                    valuta = it.valuta,
                    kurs = it.kurs,
                ).fold(
                    ifLeft = { return "Ugyldig utenlandsk inntekt".left() },
                    ifRight = { it },
                )
            }
            // Beregningen fastsetter kronebeløpet selv når fradraget har utenlandsk inntekt.
            val månedsbeløp = if (utenlandskInntekt == null) request.månedsbeløp else 0.0
            if (!månedsbeløp.isFinite() || månedsbeløp < 0.0) {
                return "Månedsbeløpet må være et tall på null eller mer".left()
            }
            FradragForMåned(
                fradragstype = fradragstype,
                månedsbeløp = månedsbeløp,
                måned = måned,
                utenlandskInntekt = utenlandskInntekt,
                tilhører = request.tilhører,
            )
        }
        try {
            HistoriskInfotrygdBeregningsgrunnlagForMåned(
                måned = måned,
                bosituasjon = månedsgrunnlag.bosituasjon,
                fradrag = fradrag,
                manueltOpphør = månedsgrunnlag.manueltOpphør?.let {
                    HistoriskInfotrygdManueltOpphør(
                        opphørsgrunn = it.opphørsgrunn,
                    )
                },
            )
        } catch (exception: IllegalArgumentException) {
            return (exception.message ?: "Ugyldig beregningsgrunnlag").left()
        }
    }
    return BeregnHistoriskInfotrygdRevurderingCommand(
        månedsgrunnlag = grunnlag,
    ).right()
}

private fun Fradragstype.erSystemtype(): Boolean = when (this) {
    Fradragstype.ForventetInntekt,
    Fradragstype.AvkortingUtenlandsopphold,
    Fradragstype.BeregnetFradragEPS,
    Fradragstype.UnderMinstenivå,
    -> true

    else -> false
}

private fun HistoriskInfotrygdBeregningResultat.toResponse() =
    HistoriskInfotrygdBeregningResponse(
        behandling = requireNotNull(revurdering).toResponse(),
        økonomiskRetning = økonomiskRetning.name,
        måneder = måneder.map {
            HistoriskInfotrygdBeregningForMånedResponse(
                måned = it.måned.toString(),
                satskategori = it.satskategori,
                bosituasjon = it.bosituasjon,
                sats = it.sats,
                epsFribeløp = it.epsFribeløp,
                epsFradrag = it.epsFradrag,
                sumFradrag = it.sumFradrag,
                fradrag = it.fradrag.map { fradrag -> fradrag.toResponse() },
                manueltOpphør = it.manueltOpphør?.let { opphør ->
                    HistoriskInfotrygdManueltOpphørResponse(
                        opphørsgrunn = opphør.opphørsgrunn,
                    )
                },
                gammeltBeløp = it.gammeltBeløp,
                nyttBeløp = it.nyttBeløp,
                differanse = it.differanse,
                nyttResultat = it.nyttResultat,
                opphørsgrunn = it.opphørsgrunn,
            )
        },
    )

private fun HistoriskInfotrygdVedtaksbrevvalg.toResponseverdi(): String = when (this) {
    HistoriskInfotrygdVedtaksbrevvalg.IKKE_VALGT -> "IKKE_VALGT"
    HistoriskInfotrygdVedtaksbrevvalg.SEND -> "SEND"
    HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND -> "IKKE_SEND"
}

private fun String?.tilRevurderingId(): HistoriskInfotrygdRevurderingId? =
    this?.let { runCatching { HistoriskInfotrygdRevurderingId(UUID.fromString(it)) }.getOrNull() }

private fun ugyldigRevurderingId() = HttpStatusCode.BadRequest.errorJson(
    message = "Ugyldig revurderings-ID",
    code = "ugyldig_historisk_infotrygd_revurdering_id",
)

private fun KunneIkkeSimulereHistoriskRevurderingService.tilResultat(): Resultat = when (this) {
    KunneIkkeSimulereHistoriskRevurderingService.FantIkkeBehandling -> fantIkkeRevurdering()
    is KunneIkkeSimulereHistoriskRevurderingService.UgyldigGrunnlag -> HttpStatusCode.Conflict.errorJson(
        begrunnelse,
        "historisk_simulering_ugyldig_grunnlag",
    )
    is KunneIkkeSimulereHistoriskRevurderingService.UgyldigOppdragsgrunnlag -> HttpStatusCode.Conflict.errorJson(
        "Kan ikke simulere med dette vedtaksgrunnlaget: $feil",
        "historisk_simulering_ugyldig_vedtaksgrunnlag",
    )
    is KunneIkkeSimulereHistoriskRevurderingService.UgyldigTilstand -> HttpStatusCode.Conflict.errorJson(
        "Behandlingen kan ikke simuleres: $feil",
        "historisk_simulering_ugyldig_tilstand",
    )
    is KunneIkkeSimulereHistoriskRevurderingService.SimuleringFeilet -> HttpStatusCode.BadGateway.errorJson(
        "Simuleringen feilet: $feil",
        "historisk_simulering_klientfeil",
    )
    KunneIkkeSimulereHistoriskRevurderingService.UgyldigResultat -> HttpStatusCode.BadGateway.errorJson(
        "Oppdrag returnerte ikke et gyldig beregningsresultat for personen. Det nye resultatet er ikke lagret.",
        "historisk_simulering_ugyldig_resultat",
    )
}

private fun fantIkkeRevurdering() = HttpStatusCode.NotFound.errorJson(
    message = "Fant ikke historisk Infotrygd-revurdering",
    code = "historisk_infotrygd_revurdering_ikke_funnet",
)

private fun KunneIkkeOppretteHistoriskInfotrygdRevurderingService.tilResultat(): Resultat = when (this) {
    KunneIkkeOppretteHistoriskInfotrygdRevurderingService.FantIngenFullførtHistoriskProjeksjon ->
        HttpStatusCode.NotFound.errorJson(
            message = "Fant ingen fullført historisk projeksjon for personen",
            code = "historisk_infotrygd_projeksjon_ikke_funnet",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.PeriodenGårForbiSisteHistoriskeMåned ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Perioden kan ikke gå forbi siste historiske måned: $sisteMåned",
            code = "historisk_infotrygd_perioden_gaar_forbi_siste_historiske_maaned",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.MånedManglerHistoriskVedtak ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Kan ikke opprette revurderingen: " +
                "Det finnes ikke et gjeldende historisk Infotrygd-vedtak for $måned. " +
                "Kontroller revurderingsperioden mot vedtaksoversikten.",
            code = "historisk_infotrygd_maaned_mangler_vedtak",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.MånedManglerHistoriskMånedsbeløp ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Det historiske vedtaket mangler månedsbeløp for $måned",
            code = "historisk_infotrygd_maaned_mangler_maanedsbeloep",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.MånedHarFlereHistoriskeMånedsbeløp ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Det historiske vedtaket har flere månedsbeløp for $måned",
            code = "historisk_infotrygd_maaned_har_flere_maanedsbeloep",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.OverlapperInnvilgetSuAppYtelse ->
        HttpStatusCode.Conflict.errorJson(
            message = "Perioden overlapper innvilget SU-app-ytelse fra $førsteInnvilgedeMåned",
            code = "historisk_infotrygd_overlapper_su_app",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.UgyldigHistoriskGrunnlag ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Det historiske grunnlaget kan ikke brukes: $begrunnelse",
            code = "ugyldig_historisk_infotrygd_grunnlag",
        )

    is KunneIkkeOppretteHistoriskInfotrygdRevurderingService.LagringFeilet -> when (val årsak = feil) {
        is KunneIkkeOppretteHistoriskInfotrygdRevurdering.OverlapperIverksattHistoriskVedtak ->
            HttpStatusCode.Conflict.errorJson(
                message = "Det finnes allerede et iverksatt historisk revurderingsvedtak for ${årsak.måned}. " +
                    "Se vedtaket som gjelder for måneden i vedtaksoversikten.",
                code = "historisk_infotrygd_revurdering_overlapper_iverksatt_vedtak",
            )

        is KunneIkkeOppretteHistoriskInfotrygdRevurdering.OverlapperÅpenBehandling ->
            Resultat.json(
                HttpStatusCode.Conflict,
                serialize(
                    OverlappendeHistoriskInfotrygdRevurderingResponse(
                        message = "Perioden overlapper en åpen historisk revurdering",
                        code = "historisk_infotrygd_revurdering_overlapper_aapen_behandling",
                        eksisterendeRevurderingId = årsak.eksisterendeRevurderingId.value,
                        sakId = årsak.sakId,
                    ),
                ),
            )

        KunneIkkeOppretteHistoriskInfotrygdRevurdering.FeilProjeksjon,
        KunneIkkeOppretteHistoriskInfotrygdRevurdering.BlandedeKildetyper,
        is KunneIkkeOppretteHistoriskInfotrygdRevurdering.ManglerGjeldendeData,
        -> HttpStatusCode.InternalServerError.errorJson(
            message = "Kunne ikke lagre historisk Infotrygd-revurdering",
            code = "kunne_ikke_lagre_historisk_infotrygd_revurdering",
        )
    }
}

private fun KunneIkkeEndreHistoriskInfotrygdRevurdering.tilResultat(): Resultat = when (this) {
    KunneIkkeEndreHistoriskInfotrygdRevurdering.FantIkkeBehandling -> fantIkkeRevurdering()
    is KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand ->
        HttpStatusCode.Conflict.errorJson(
            message = "Behandlingen kan ikke endres i gjeldende tilstand: $begrunnelse",
            code = "historisk_infotrygd_revurdering_ugyldig_tilstand",
        )
}

private fun KunneIkkeBeregneHistoriskInfotrygdRevurderingService.tilResultat(): Resultat = when (this) {
    KunneIkkeBeregneHistoriskInfotrygdRevurderingService.FantIkkeBehandling ->
        fantIkkeRevurdering()
    is KunneIkkeBeregneHistoriskInfotrygdRevurderingService.UgyldigGrunnlag ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Beregningsgrunnlaget kan ikke brukes: $begrunnelse",
            code = "ugyldig_historisk_infotrygd_beregningsgrunnlag",
        )
}

private fun KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.tilResultat(): Resultat = when (this) {
    KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.FantIkkeBehandling -> fantIkkeRevurdering()
    KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.ManglerBeregning ->
        HttpStatusCode.Conflict.errorJson(
            message = "Behandlingen må beregnes før forhåndsvarselet kan lages",
            code = "historisk_infotrygd_forhandsvarsel_mangler_beregning",
        )
    KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.ManglerFritekst ->
        HttpStatusCode.BadRequest.errorJson(
            message = "Fritekst må fylles ut",
            code = "historisk_infotrygd_forhandsvarsel_mangler_fritekst",
        )
    is KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.KunneIkkeGenererePdf ->
        HttpStatusCode.InternalServerError.errorJson(
            message = "Kunne ikke generere forhåndsvarselet",
            code = "historisk_infotrygd_forhandsvarsel_pdf_feilet",
        )
}

private fun KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.tilResultat(): Resultat = when (this) {
    KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.FantIkkeBehandling -> fantIkkeRevurdering()
    KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.UventetDokumenttype ->
        HttpStatusCode.InternalServerError.errorJson(
            message = "Forhåndsvarselet fikk feil dokumenttype",
            code = "historisk_infotrygd_forhandsvarsel_feil_dokumenttype",
        )
    is KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.UgyldigTilstand ->
        HttpStatusCode.Conflict.errorJson(
            message = "Forhåndsvarselet kan ikke sendes: $begrunnelse",
            code = "historisk_infotrygd_forhandsvarsel_ugyldig_tilstand",
        )
    is KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.KunneIkkeGenererePdf ->
        HttpStatusCode.InternalServerError.errorJson(
            message = "Kunne ikke generere forhåndsvarselet",
            code = "historisk_infotrygd_forhandsvarsel_pdf_feilet",
        )
}

private fun KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.tilResultat(): Resultat = when (this) {
    KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.FantIkkeBehandling -> fantIkkeRevurdering()
    KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.SkalIkkeSendeBrev ->
        HttpStatusCode.Conflict.errorJson(
            message = "Vedtaksbrevvalget er ikke SEND",
            code = "historisk_infotrygd_vedtaksbrev_skal_ikke_sendes",
        )
    is KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.KunneIkkeLageBrevgrunnlag ->
        HttpStatusCode.UnprocessableEntity.errorJson(
            message = "Behandlingen kan ikke uttrykkes korrekt med dagens revurderingsbrev: $feil",
            code = when (feil) {
                KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando.ManglerBeregning ->
                    "historisk_infotrygd_vedtaksbrev_mangler_beregning"
                KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando.ManglerFritekst ->
                    "historisk_infotrygd_vedtaksbrev_mangler_fritekst"
            },
        )
    is KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.KunneIkkeGenererePdf ->
        HttpStatusCode.InternalServerError.errorJson(
            message = "Kunne ikke generere vedtaksbrevutkast",
            code = "historisk_infotrygd_vedtaksbrev_pdf_feilet",
        )
}
