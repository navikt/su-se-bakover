package no.nav.su.se.bakover.service.brev

import no.nav.su.se.bakover.client.stubs.azure.AzureClientStub
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.images.ImagePullPolicy
import org.testcontainers.images.PullPolicy
import org.testcontainers.utility.DockerImageName
import java.time.Duration

/**
 * Felles lås for testklasser som bruker pdf-bygger-containeren. Brukes med `@ResourceLock(PDF_BYGGER_RESSURS)`,
 * slik at bare én klasse sender bestillinger om gangen. Klassen styrer selv hvor mange bestillinger den sender
 * samtidig, slik at den samlede lasten mot containeren er kjent. På maskiner med arm64 kjører amd64-bildet emulert.
 */
const val PDF_BYGGER_RESSURS = "pdf-bygger"

/**
 * I CI hentes alltid nyeste bilde. Lokalt hentes bildet bare når det mangler eller det lokale bildet ble bygget
 * for mer enn et døgn siden, slik at en vanlig testkjøring sjelden venter på nedlasting. Alderen regnes fra når
 * bildet ble bygget, ikke fra når det ble hentet. Er `main` uendret, blir hentingen bare en rask sjekk.
 * GitHub Actions setter `CI=true`.
 */
private val pullPolicy: ImagePullPolicy =
    if (System.getenv("CI") == "true") PullPolicy.alwaysPull() else PullPolicy.ageBased(Duration.ofDays(1))

/**
 * Starter én pdf-bygger-container per JVM og deler den mellom alle testklasser som bruker extensionen.
 * Containeren stoppes når rot-konteksten lukkes.
 */
class PdfByggerExtension : ParameterResolver {
    companion object {
        private const val KEY = "GLOBAL_PDF_BYGGER"
    }

    private class PdfByggerContainer : ExtensionContext.Store.CloseableResource {
        private val container = GenericContainer(
            // Produksjon bruker pdf-bygger som pensjonsbrev deployer selv, så testene følger main. Da oppdager vi
            // det om en ny pdf-bygger ikke lenger godtar bestillingene våre. Se [pullPolicy].
            DockerImageName.parse("ghcr.io/navikt/pensjonsbrev/pdf-bygger:main"),
        )
            .withImagePullPolicy(pullPolicy)
            .withExposedPorts(8080)
            .withCreateContainerCmdModifier { it.withPlatform("linux/amd64") }
            .withEnv("JAVA_TOOL_OPTIONS", "-Dio.ktor.development=true")
            .waitingFor(Wait.forHttp("/isReady").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(3)))
            .also { it.start() }

        val klient = PdfByggerKlientImpl(
            "http://${container.host}:${container.getMappedPort(8080)}/",
            AzureClientStub,
            "",
        )

        override fun close() {
            container.stop()
        }
    }

    override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Boolean {
        return parameterContext.parameter.type == PdfByggerKlientImpl::class.java
    }

    override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): PdfByggerKlientImpl {
        val store = extensionContext.root.getStore(ExtensionContext.Namespace.GLOBAL)
        return (store.getOrComputeIfAbsent(KEY) { PdfByggerContainer() } as PdfByggerContainer).klient
    }
}
