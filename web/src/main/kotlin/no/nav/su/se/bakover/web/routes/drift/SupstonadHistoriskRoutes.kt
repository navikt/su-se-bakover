package no.nav.su.se.bakover.web.routes.drift

import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import no.nav.su.se.bakover.client.historisk.CountRequest
import no.nav.su.se.bakover.client.historisk.UttrekkRequest
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.infrastructure.correlation.DiagnosticContext
import no.nav.su.se.bakover.common.infrastructure.nais.erLeaderPod
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.authorize
import no.nav.su.se.bakover.common.infrastructure.web.errorJson
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withBody
import no.nav.su.se.bakover.common.nais.LeaderPodLookup
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.service.historisk.KunneIkkeKonvertereHistoriskeData
import no.nav.su.se.bakover.service.historisk.KunneIkkeSletteHistoriskAlderProjeksjon
import no.nav.su.se.bakover.service.historisk.KunneIkkeSletteImport
import no.nav.su.se.bakover.service.historisk.SupstonadHistoriskService
import org.slf4j.LoggerFactory
import java.util.UUID

internal fun Route.supstonadHistoriskRoutes(
    supstonadHistoriskService: SupstonadHistoriskService,
    leaderPodLookup: LeaderPodLookup,
) {
    val log = LoggerFactory.getLogger("SupstonadHistoriskRoutes")

    post("$DRIFT_PATH/supstonadhistorisk/tellrader") {
        authorize(Brukerrolle.Drift) {
            call.withBody<CountRequest> { body ->
                log.info("SupstonadHistoriskRoutes: tellRader kalt for tabell '{}'", body.tabellnavn)
                supstonadHistoriskService.tellRader(body.tabellnavn).fold(
                    ifLeft = { feil ->
                        call.svar(
                            HttpStatusCode.fromValue(feil.httpStatus).errorJson(
                                message = feil.message,
                                code = "supstonad_historisk_feil",
                            ),
                        )
                    },
                    ifRight = { svar ->
                        call.svar(Resultat.json(HttpStatusCode.OK, serialize(svar)))
                    },
                )
            }
        }
    }

    post("$DRIFT_PATH/supstonadhistorisk/hentuttrekk") {
        authorize(Brukerrolle.Drift) {
            call.withBody<UttrekkRequest> { body ->
                log.info("SupstonadHistoriskRoutes: hentUttrekk kalt for tabell '{}'", body.tabellnavn)
                if (body.antallRader <= 0) {
                    return@withBody call.svar(
                        HttpStatusCode.BadRequest.errorJson(
                            message = "antallRader må være større enn 0",
                            code = "supstonad_historisk_ugyldig_antall_rader",
                        ),
                    )
                }
                supstonadHistoriskService.hentUttrekk(
                    tabellnavn = body.tabellnavn,
                    antallRader = body.antallRader,
                    iterator = body.iterator,
                ).fold(
                    ifLeft = { feil ->
                        call.svar(
                            HttpStatusCode.fromValue(feil.httpStatus).errorJson(
                                message = feil.message,
                                code = "supstonad_historisk_feil",
                            ),
                        )
                    },
                    ifRight = { svar ->
                        call.svar(Resultat.json(HttpStatusCode.OK, serialize(svar)))
                    },
                )
            }
        }
    }

    route("$DRIFT_PATH/supstonadhistorisk/import") {
        get {
            authorize(Brukerrolle.Drift) {
                call.svar(Resultat.json(HttpStatusCode.OK, serialize(supstonadHistoriskService.hentAlleImporter())))
            }
        }

        post {
            authorize(Brukerrolle.Drift) {
                if (!leaderPodLookup.erLeaderPod()) {
                    return@authorize call.svar(
                        HttpStatusCode.ServiceUnavailable.errorJson(
                            "Denne poden er ikke leader og kan ikke starte import",
                            "ikke_leader",
                        ),
                    )
                }
                log.info("SupstonadHistoriskRoutes: importerAlleTabeller")
                CoroutineScope(Dispatchers.IO).launch {
                    supstonadHistoriskService.importerAlleTabeller(
                        midlertidigUtenValidering = true,
                    )
                }
                call.svar(Resultat.accepted())
            }
        }

        delete("{importId}") {
            authorize(Brukerrolle.Drift) {
                val importId = call.parameters["importId"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                    ?: return@authorize call.svar(
                        HttpStatusCode.BadRequest.errorJson("Ugyldig importId", "ugyldig_import_id"),
                    )
                supstonadHistoriskService.slettImport(importId).fold(
                    ifLeft = { feil ->
                        call.svar(
                            when (feil) {
                                KunneIkkeSletteImport.IkkeFunnet ->
                                    HttpStatusCode.NotFound.errorJson(
                                        "Fant ikke import $importId",
                                        "import_ikke_funnet",
                                    )

                                KunneIkkeSletteImport.ImportPågår ->
                                    HttpStatusCode.Conflict.errorJson(
                                        "Import $importId pågår og kan ikke slettes",
                                        "import_pågår",
                                    )
                                KunneIkkeSletteImport.HarProjeksjon ->
                                    HttpStatusCode.Conflict.errorJson(
                                        "Importen brukes av projeksjonen. Slett projeksjonen før du sletter importen.",
                                        "import_har_projeksjon",
                                    )
                            },
                        )
                    },
                    ifRight = { call.svar(Resultat.json(HttpStatusCode.OK, """{"importId":"$importId"}""")) },
                )
            }
        }

        get("{importId}/konvertering") {
            authorize(Brukerrolle.Drift) {
                val importId = call.parameters["importId"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                    ?: return@authorize call.svar(
                        HttpStatusCode.BadRequest.errorJson("Ugyldig importId", "ugyldig_import_id"),
                    )
                call.svar(
                    Resultat.json(
                        HttpStatusCode.OK,
                        supstonadHistoriskService.hentAldersprojeksjon(importId)?.let { serialize(it) } ?: "null",
                    ),
                )
            }
        }

        delete("{importId}/konvertering") {
            authorize(Brukerrolle.Drift) {
                val importId = call.parameters["importId"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                    ?: return@authorize call.svar(
                        HttpStatusCode.BadRequest.errorJson("Ugyldig importId", "ugyldig_import_id"),
                    )
                supstonadHistoriskService.slettAldersprojeksjon(importId).fold(
                    ifLeft = { feil ->
                        call.svar(
                            when (feil) {
                                KunneIkkeSletteHistoriskAlderProjeksjon.IkkeFunnet ->
                                    HttpStatusCode.NotFound.errorJson(
                                        "Fant ikke konvertering for import $importId",
                                        "historisk_alderskonvertering_ikke_funnet",
                                    )
                                KunneIkkeSletteHistoriskAlderProjeksjon.ProjeksjonPågår ->
                                    HttpStatusCode.Conflict.errorJson(
                                        "Konverteringen pågår og kan ikke slettes",
                                        "historisk_alderskonvertering_pågår",
                                    )
                                KunneIkkeSletteHistoriskAlderProjeksjon.ProjeksjonIBruk ->
                                    HttpStatusCode.Conflict.errorJson(
                                        "Projeksjonen brukes som grunnlag for en revurdering. Sletting må håndteres manuelt.",
                                        "historisk_aldersprojeksjon_i_bruk",
                                    )
                            },
                        )
                    },
                    ifRight = { call.svar(Resultat.json(HttpStatusCode.NoContent, "")) },
                )
            }
        }

        post("{importId}/konverter") {
            authorize(Brukerrolle.Drift) {
                val importId = call.parameters["importId"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                    ?: return@authorize call.svar(
                        HttpStatusCode.BadRequest.errorJson("Ugyldig importId", "ugyldig_import_id"),
                    )
                if (!call.request.queryParameters.isEmpty()) {
                    return@authorize call.svar(
                        HttpStatusCode.BadRequest.errorJson(
                            "Konvertering tar ikke imot parametere i URL-en",
                            "konvertering_stotter_ikke_sporreparametere",
                        ),
                    )
                }
                if (!leaderPodLookup.erLeaderPod()) {
                    return@authorize call.svar(
                        HttpStatusCode.ServiceUnavailable.errorJson("Denne poden kan ikke starte konvertering", "ikke_leader"),
                    )
                }
                supstonadHistoriskService.opprettAldersprojeksjon(importId).fold(
                    ifLeft = { feil ->
                        val resultat = when (feil) {
                            is KunneIkkeKonvertereHistoriskeData.ImportIkkeFunnet ->
                                HttpStatusCode.NotFound.errorJson(
                                    "Fant ikke import ${feil.importId}",
                                    "import_ikke_funnet",
                                )
                            KunneIkkeKonvertereHistoriskeData.ProjeksjonFinnes ->
                                HttpStatusCode.Conflict.errorJson(
                                    "Det finnes allerede en projeksjon. Slett den før du starter en ny konvertering.",
                                    "historisk_aldersprojeksjon_finnes",
                                )
                            KunneIkkeKonvertereHistoriskeData.ImportIkkeKlar ->
                                HttpStatusCode.Conflict.errorJson(
                                    "Importen må være fullført og ikke under sletting.",
                                    "historisk_import_ikke_klar",
                                )
                            is KunneIkkeKonvertereHistoriskeData.UventetFeil ->
                                HttpStatusCode.InternalServerError.errorJson(
                                    "Kunne ikke starte historisk alderskonvertering",
                                    "historisk_alderskonvertering_kunne_ikke_startes",
                                )
                        }
                        call.svar(resultat)
                    },
                    ifRight = { startet ->
                        val diagnosticContext = DiagnosticContext.capture()
                        CoroutineScope(Dispatchers.IO).launch {
                            diagnosticContext.useSuspending {
                                supstonadHistoriskService
                                    .konverterAldersstønader(importId, startet)
                                    .onLeft {
                                        log.error(
                                            "Historisk alderskonvertering feilet for import {}: {}",
                                            importId,
                                            it,
                                        )
                                    }
                            }
                        }
                        call.svar(Resultat.accepted())
                    },
                )
            }
        }
    }
}
