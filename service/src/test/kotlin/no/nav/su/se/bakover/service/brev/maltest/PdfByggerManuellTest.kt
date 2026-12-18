package no.nav.su.se.bakover.service.brev.maltest

import arrow.core.getOrElse
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.PDF_BYGGER_RESSURS
import no.nav.su.se.bakover.service.brev.PdfByggerExtension
import no.nav.su.se.bakover.service.brev.maltest.eksempler.revurderingAvInntektPdf
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import java.nio.file.Files
import java.nio.file.Path

/**
 * Test som kjøres manuelt for å produsere PDF-er under utvikling.
 * @Disabled fjernes midlertidig. Docker med colima profil pdf-test må kjøre.
 * PDF-ene havner i `service/build/pdf-eksempler/`.
 */
@Disabled("Kjøres manuelt ved behov for å generere PDF-er")
@ExtendWith(PdfByggerExtension::class)
@ResourceLock(PDF_BYGGER_RESSURS)
@Execution(ExecutionMode.SAME_THREAD)
internal class PdfByggerManuellTest(private val klient: PdfByggerKlientImpl) {

    private val mappe: Path = Path.of("build", "pdf-eksempler")

    @Test
    fun `lag pdf med PdfBygger`() {
        Files.createDirectories(mappe)
        // Finns eksempler for ulike PdfInnhold i brev/maltest/eksempler
        val pdfInnold = listOf(
            revurderingAvInntektPdf,
        )
        pdfInnold.forEachIndexed { index, innhold ->
            val navn = "${innhold.javaClass.name}-$index"
            val pdf = klient.lagPdf(bestillingFor(innhold)).getOrElse {
                throw AssertionError("pdf-bygger avviste «$navn»: $it")
            }
            val fil = mappe.resolve("${filnavn(navn)}.pdf")
            Files.write(fil, pdf.getContent())
            println("Lagret ${fil.toAbsolutePath()}")
        }
    }

    private fun filnavn(navn: String): String =
        navn.lowercase().replace(Regex("[^a-z0-9æøå]+"), "-").trim('-')
}
