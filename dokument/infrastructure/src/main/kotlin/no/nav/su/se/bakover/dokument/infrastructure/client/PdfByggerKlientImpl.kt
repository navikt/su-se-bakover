package no.nav.su.se.bakover.dokument.infrastructure.client

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import com.github.kittinunf.fuel.core.extensions.authentication
import com.github.kittinunf.fuel.httpPost
import dokument.domain.PdfByggerKlientFeil
import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.generer.bygger.PdfBestilling
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import no.nav.su.se.bakover.common.CORRELATION_ID_HEADER
import no.nav.su.se.bakover.common.auth.AzureAd
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.infrastructure.correlation.getOrCreateCorrelationIdFromThreadLocal
import no.nav.su.se.bakover.common.jsonNode
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.sikkerLogg
import org.slf4j.LoggerFactory
import java.time.Duration
import kotlin.jvm.java

class PdfByggerKlientImpl(
    private val baseUrl: String,
    private val azureAd: AzureAd,
    private val clientId: String,
    private val timeout: Duration = Duration.ofSeconds(60),
) : PensjonPdfByggerKlient {
    private val log = LoggerFactory.getLogger(this::class.java)

    override fun lagPdf(bestilling: PdfBestilling): Either<PdfByggerKlientFeil, PdfA> {
        // TODO ta stilling til om vi ønsker å bruke begge eller bare en
        val (sti, request) = when (bestilling) {
            is PdfBestilling.Brev -> "v2/produserBrev" to serialize(bestilling.request)
            is PdfBestilling.Dokument -> "produserDokument" to serialize(bestilling.request)
        }

        val korrelasjonsId = getOrCreateCorrelationIdFromThreadLocal().toString()
        return Either.catch {
            val token = azureAd.getSystemToken(clientId)
            fun sendBestilling() = "$baseUrl/$sti".httpPost()
                .authentication().bearer(token)
                .header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                .header(HttpHeaders.Accept, ContentType.Application.Json.toString())
                .header("X-Request-ID", korrelasjonsId)
                .header("Nav-Callid", korrelasjonsId)
                .header(CORRELATION_ID_HEADER, korrelasjonsId)
                .timeout(timeout.toMillis().toInt())
                .body(request).responseString()

            val førsteForsøk = sendBestilling()
            val status = førsteForsøk.second.statusCode
            val prøvPåNytt = førsteForsøk.third.fold(
                { false },
                { feil ->
                    !Thread.currentThread().isInterrupted &&
                        feil.exception !is InterruptedException &&
                        (status == -1 || status in retryStatuser)
                },
            )
            val (_, response, result) = if (prøvPåNytt) {
                log.warn("Kall mot pdf-bygger feilet på /{} (status {}). Prøver én gang til.", sti, status)
                sendBestilling()
            } else {
                førsteForsøk
            }

            result.fold(
                {
                    val bytes = requireNotNull(jsonNode(it)["bytes"]?.binaryValue()) {
                        "Svar fra pdf-bygger mangler PDF-bytes"
                    }
                    PdfA(bytes).right()
                },
                {
                    log.error("pdf-bygger svarte ${response.statusCode} på /$sti. Se sikkerlogg for detaljer.")
                    sikkerLogg.error("pdf-bygger svarte ${response.statusCode} på /$sti: ${response.body()}")
                    PdfByggerKlientFeil.left()
                },
            )
        }.getOrElse {
            log.error("Kall mot pdf-bygger feilet på /$sti. Se sikkerlogg for detaljer.")
            sikkerLogg.error("Kall mot pdf-bygger feilet på /$sti", it)
            PdfByggerKlientFeil.left()
        }
    }

    private companion object {
        val retryStatuser = setOf(
            HttpStatusCode.InternalServerError.value,
            HttpStatusCode.BadGateway.value,
            HttpStatusCode.ServiceUnavailable.value,
            HttpStatusCode.GatewayTimeout.value,
        )
    }
}
