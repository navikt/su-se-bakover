package no.nav.su.se.bakover.web

import com.fasterxml.jackson.annotation.JsonProperty
import io.ktor.client.HttpClient
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.parameters
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.tid.endOfMonth
import no.nav.su.se.bakover.common.domain.tid.startOfMonth
import no.nav.su.se.bakover.common.infrastructure.web.Resultat
import no.nav.su.se.bakover.common.infrastructure.web.svar
import no.nav.su.se.bakover.common.infrastructure.web.withBody
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.test.application.TokenKilde
import no.nav.su.se.bakover.test.application.tokenKildeKey
import no.nav.su.se.bakover.test.fixedLocalDate
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.web.routes.søknad.SØKNAD_PATH
import no.nav.su.se.bakover.web.søknad.ny.nyDigitalSøknad
import no.nav.su.se.bakover.web.søknadsbehandling.opprettAvslåttSøknadsbehandlingPgaVilkår
import no.nav.su.se.bakover.web.søknadsbehandling.opprettInnvilgetSøknadsbehandling

/**
 * Dev-rutene kaller den lokale appen over HTTP, slik frontend gjør. Lokalt godtar appen bare tokens fra
 * mock-oauth2-server (samme utsteder som frontend bruker), ikke stub-tokens fra testhjelperne.
 * Derfor henter [localClient] tokens fra mock-oauth2-server via [tokenKildeKey].
 */
val localClient = HttpClient(Java) {
    defaultRequest {
        url("http://localhost:8080")
    }
}.apply {
    attributes.put(tokenKildeKey, MockOauth2TokenKilde)
}

/**
 * Samme server som `AZURE_APP_WELL_KNOWN_URL` peker på lokalt (se `AzureConfig.createLocalConfig`).
 * Mappingen for `nav_ident` ligger i su-se-framover: `.docker/mock-oauth2-config.json`.
 */
private const val MOCK_OAUTH2_TOKEN_URL = "http://localhost:4321/default/token"

private val mockOauth2Client = HttpClient(Java)

private data class MockOauth2TokenSvar(
    @JsonProperty("access_token") val accessToken: String,
)

/**
 * Henter et token med `aud: su-se-bakover`, alle gruppene og `navIdent` som `NAVident`.
 * Hjelperne bruker ulike identer for saksbehandler og attestant, så attestering fungerer uten kodeendringer.
 */
private data object MockOauth2TokenKilde : TokenKilde {
    override suspend fun hentToken(navIdent: String): String {
        val respons = mockOauth2Client.submitForm(
            url = MOCK_OAUTH2_TOKEN_URL,
            formParameters = parameters {
                append("grant_type", "client_credentials")
                append("client_id", "su-se-bakover-dev-ruter")
                append("client_secret", "ikke-i-bruk-lokalt")
                append("scope", "su-se-bakover")
                append("nav_ident", navIdent)
            },
        )
        check(respons.status == HttpStatusCode.OK) {
            "Fikk ikke token fra mock-oauth2-server ($MOCK_OAUTH2_TOKEN_URL): ${respons.status}. Kjører docker compose i su-se-framover?"
        }
        return deserialize<MockOauth2TokenSvar>(respons.bodyAsText()).accessToken
    }
}

internal fun Route.testDataRoutes() {
    data class NySøknadBody(
        val fnr: String?,
    )
    post("$SØKNAD_PATH/dev/ny/uføre") {
        call.withBody<NySøknadBody> {
            val res = nyDigitalSøknad(
                fnr = it.fnr ?: Fnr.generer().toString(),
                client = localClient,
            )
            call.svar(Resultat.json(HttpStatusCode.OK, res))
        }
    }

    data class NySøknadsbehandlingBody(
        val fnr: String?,
        val resultat: String?,
        val fraOgMed: String?,
        val tilOgMed: String?,
    )
    post("søknadsbehandling/dev/ny/iverksatt") {
        call.withBody<NySøknadsbehandlingBody> {
            call.svar(
                Resultat.json(
                    HttpStatusCode.OK,
                    if (it.resultat == "innvilget") {
                        opprettInnvilgetSøknadsbehandling(
                            fnr = it.fnr ?: Fnr.generer().toString(),
                            fraOgMed = it.fraOgMed ?: fixedLocalDate.startOfMonth().toString(),
                            tilOgMed = it.tilOgMed ?: fixedLocalDate.startOfMonth().plusMonths(11).endOfMonth().toString(),
                            client = localClient,
                            appComponents = null,
                        )
                    } else {
                        opprettAvslåttSøknadsbehandlingPgaVilkår(
                            fnr = it.fnr ?: Fnr.generer().toString(),
                            fraOgMed = it.fraOgMed ?: fixedLocalDate.startOfMonth().toString(),
                            tilOgMed = it.tilOgMed ?: fixedLocalDate.startOfMonth().plusMonths(11).endOfMonth().toString(),
                            client = localClient,
                        )
                    },
                ),
            )
        }
    }
}
