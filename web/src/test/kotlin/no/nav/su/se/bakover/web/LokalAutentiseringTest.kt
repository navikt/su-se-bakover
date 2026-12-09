package no.nav.su.se.bakover.web

import com.auth0.jwk.Jwk
import com.auth0.jwk.JwkProvider
import com.auth0.jwk.SigningKeyNotFoundException
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.kotest.matchers.shouldBe
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders.Authorization
import io.ktor.http.HttpStatusCode.Companion.OK
import io.ktor.http.HttpStatusCode.Companion.Unauthorized
import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.common.auth.AzureAd
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig.RuntimeEnvironment
import no.nav.su.se.bakover.common.infrastructure.web.suUserContext
import no.nav.su.se.bakover.common.infrastructure.web.withUser
import no.nav.su.se.bakover.test.applicationConfig
import no.nav.su.se.bakover.test.jwt.asBearerToken
import org.junit.jupiter.api.Test
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.Date

/**
 * Lokalt verifiseres tokens som i Nais, mot mock-oauth2-server i stedet for Entra ID. Ident, navn og grupper leses fra
 * tokenet, og stub-tokens fra testhjelperne godtas ikke. [AuthenticationTest] kjører i [RuntimeEnvironment.Test] og
 * dekker ikke dette.
 */
internal class LokalAutentiseringTest {

    @Test
    fun `mock-oauth2-token gir ident og navn fra tokenet lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token()).apply {
                status shouldBe OK
                bodyAsText() shouldBe "Z990000|Lokal Utvikler"
            }
        }
    }

    @Test
    fun `saksbehandler og attestant kan være ulike personer lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token(navIdent = "Z990001", navn = "Saks Behandler")).bodyAsText() shouldBe "Z990001|Saks Behandler"
            hentMeg(mockOauth2Token(navIdent = "Z990002", navn = "Atte Stant")).bodyAsText() shouldBe "Z990002|Atte Stant"
        }
    }

    @Test
    fun `mock-oauth2-token med feil audience avvises lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token(audience = "feil-audience")).status shouldBe Unauthorized
        }
    }

    @Test
    fun `scope-form som audience avvises, slik Entra ID aldri utsteder den`() {
        medApp(RuntimeEnvironment.Local) {
            val clientId = config(RuntimeEnvironment.Local).azure.clientId
            hentMeg(mockOauth2Token(audience = "api://$clientId/.default")).status shouldBe Unauthorized
        }
    }

    @Test
    fun `mock-oauth2-token med ukjent issuer avvises lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token(issuer = "http://ukjent-issuer")).status shouldBe Unauthorized
        }
    }

    @Test
    fun `mock-oauth2-token uten gyldig gruppe avvises lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token(grupper = emptyList())).status shouldBe Unauthorized
            hentMeg(mockOauth2Token(grupper = listOf("ukjent-gruppe"))).status shouldBe Unauthorized
        }
    }

    @Test
    fun `utgått mock-oauth2-token avvises lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            hentMeg(mockOauth2Token(expiresAt = Date(0))).status shouldBe Unauthorized
        }
    }

    @Test
    fun `token uten nøkkel-id avvises lokalt`() {
        medApp(RuntimeEnvironment.Local) {
            val utenKeyId = JWT.create()
                .withIssuer(MOCK_OAUTH2_ISSUER)
                .withAudience(config(RuntimeEnvironment.Local).azure.clientId)
                .withArrayClaim("groups", alleGrupper.toTypedArray())
                .withExpiresAt(Date(Long.MAX_VALUE))
                .sign(Algorithm.RSA256(mockOauth2Public, mockOauth2Private))
            hentMeg(utenKeyId).status shouldBe Unauthorized
        }
    }

    @Test
    fun `stub-token fra testhjelperne avvises lokalt og i Nais-miljøer`() {
        listOf(RuntimeEnvironment.Local, RuntimeEnvironment.Dev, RuntimeEnvironment.Prod).forEach { miljø ->
            medApp(miljø) {
                hentMeg(jwtStub.createJwtToken()).status shouldBe Unauthorized
            }
        }
    }

    private companion object {
        const val MOCK_OAUTH2_ISSUER = "http://localhost:4321/default"
        const val MOCK_OAUTH2_KEY_ID = "mock-oauth2-key"

        private val mockOauth2Nøkler = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.genKeyPair()
        val mockOauth2Public = mockOauth2Nøkler.public as RSAPublicKey
        val mockOauth2Private = mockOauth2Nøkler.private as RSAPrivateKey

        val mockOauth2JwkProvider = JwkProvider { keyId ->
            if (keyId != MOCK_OAUTH2_KEY_ID) throw SigningKeyNotFoundException("Ukjent nøkkel $keyId", null)
            Jwk.fromValues(
                mapOf(
                    "kid" to MOCK_OAUTH2_KEY_ID,
                    "kty" to "RSA",
                    "alg" to "RS256",
                    "e" to Base64.getUrlEncoder().encodeToString(mockOauth2Public.publicExponent.toByteArray()),
                    "n" to Base64.getUrlEncoder().encodeToString(mockOauth2Public.modulus.toByteArray()),
                ),
            )
        }

        val mockOauth2AzureAd = object : AzureAd {
            override fun onBehalfOfToken(originalToken: String, otherAppId: String) = originalToken
            override val jwksUri = "http://brukes-ikke/jwks"
            override fun getSystemToken(otherAppId: String) = "token"
            override val issuer = MOCK_OAUTH2_ISSUER
        }

        fun config(miljø: RuntimeEnvironment): ApplicationConfig = applicationConfig().copy(runtimeEnvironment = miljø)

        val alleGrupper: List<String> = config(RuntimeEnvironment.Local).azure.groups.asList()

        /** Samme claims som mock-oauth2-server utsteder lokalt (se `.docker/mock-oauth2-config.json` i su-se-framover). */
        fun mockOauth2Token(
            issuer: String = MOCK_OAUTH2_ISSUER,
            audience: String = config(RuntimeEnvironment.Local).azure.clientId,
            navIdent: String = "Z990000",
            navn: String = "Lokal Utvikler",
            grupper: List<String> = alleGrupper,
            expiresAt: Date = Date(Long.MAX_VALUE),
        ): String = JWT.create()
            .withKeyId(MOCK_OAUTH2_KEY_ID)
            .withIssuer(issuer)
            .withAudience(audience)
            .withClaim("NAVident", navIdent)
            .withClaim("name", navn)
            .withArrayClaim("groups", grupper.toTypedArray())
            .withExpiresAt(expiresAt)
            .sign(Algorithm.RSA256(mockOauth2Public, mockOauth2Private))

        fun Application.medMeg(miljø: RuntimeEnvironment) {
            val config = config(miljø)
            configureAuthentication(mockOauth2AzureAd, config) { mockOauth2JwkProvider }
            routing {
                authenticate("jwt") {
                    withUser(config) {
                        get(SECURE_ENDPOINT) {
                            call.respondText("${call.suUserContext.navIdent}|${call.suUserContext.navn}")
                        }
                    }
                }
            }
        }

        fun medApp(miljø: RuntimeEnvironment, test: suspend ApplicationTestBuilder.() -> Unit) {
            testApplication {
                application { medMeg(miljø) }
                test()
            }
        }

        suspend fun ApplicationTestBuilder.hentMeg(token: String): HttpResponse =
            client.get(SECURE_ENDPOINT) { header(Authorization, token.asBearerToken()) }
    }
}
