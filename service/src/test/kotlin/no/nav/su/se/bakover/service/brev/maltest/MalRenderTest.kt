package no.nav.su.se.bakover.service.brev.maltest

import arrow.core.getOrElse
import dokument.domain.generer.PdfInnhold
import io.kotest.assertions.withClue
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.PDF_BYGGER_RESSURS
import no.nav.su.se.bakover.service.brev.PdfByggerExtension
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.DynamicContainer
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock

/**
 * Sender maleksemplene til pdf-bygger i en testcontainer. Hver PDF krever en LaTeX-kompilering, så testen
 * sender bare det som kan gi et nytt resultat:
 *
 * - E9 eksempel: pdf-bygger godtar bestillingen og lager en PDF som kan åpnes og har minst én side. Gjelder
 *   alle eksempler, fordi ulike data gir ulike grener i malen.
 * - E9 tom og full: samme kontroll for alt-tomt og alt-fullt innhold. Kjøres én gang per mal ([PdfInnhold]-klasse),
 *   fordi variantene ser like ut for eksempler av samme mal.
 * - E10: innsendt tekst kommer gjennom PDF-renderingen. Malen får fire linjer med hvert sitt sporingsmerke og
 *   vanskelige tegn. Hvert merke skal finnes i rekkefølge, og tegnene på linjen skal stå i rekkefølge rett etter
 *   sitt eget merke. Et tegn som forsvinner, kan dermed ikke skjules av at det samme tegnet står et annet sted
 *   i brevet. Kjøres én gang per mal. Rekkefølge og gjentakelser i resten av teksten sjekkes billigere i
 *   markup-treet (E7).
 *
 * Tilfeldige varianter sjekkes i [MalEgenskapTest] på markup-treet, uten Docker.
 * Variantene er faste, så en feil her kan alltid gjenskapes med samme kode.
 */
@ExtendWith(PdfByggerExtension::class)
@ResourceLock(PDF_BYGGER_RESSURS)
@Execution(ExecutionMode.SAME_THREAD)
internal class MalRenderTest(private val klient: PdfByggerKlientImpl) {

    @TestFactory
    fun `pdf-bygger lager gyldig PDF for alle maler`(): List<DynamicContainer> {
        val førstePerMal = malEksempler.distinctBy { it.innhold::class }.toSet()
        return malEksempler.map { eksempel ->
            val førsteAvMalen = eksempel in førstePerMal
            val varianter = if (førsteAvMalen) fasteVarianter(eksempel) else fasteVarianter(eksempel).take(1)
            val e9 = varianter.map { variant ->
                DynamicTest.dynamicTest("E9 ${variant.navn}") { lagPdfTekst(variant.innhold) }
            }
            val e10 = eksempel.innsendtTekst?.takeIf { førsteAvMalen }?.let {
                DynamicTest.dynamicTest("E10 innsendt tekst kommer gjennom renderingen") {
                    val pdfTekst = lagPdfTekst(medInnsendtTekst(eksempel, sporingstekst))
                    sporingslinjerFinnesI(pdfTekst)
                }
            }
            DynamicContainer.dynamicContainer(eksempel.navn, e9 + listOfNotNull(e10))
        }
    }

    private fun lagPdfTekst(innhold: PdfInnhold): String {
        val pdf = klient.lagPdf(bestillingFor(innhold)).getOrElse {
            throw AssertionError("E9: pdf-bygger avviste bestillingen. Svaret fra pdf-bygger står i sikkerloggen.")
        }.getContent()
        return Loader.loadPDF(pdf).use { dokument ->
            dokument.numberOfPages shouldBeGreaterThan 0
            PDFTextStripper().getText(dokument)
        }
    }
}

/** Merke først på linjen, deretter tegnene som skal komme gjennom. Merkene finnes ikke ellers i brevene. */
private val sporingslinjer = listOf(
    "SPORA æøå ÆØÅ",
    "SPORB & % $ # _",
    "SPORC { } ~ ^ \\",
    "SPORD < > « » – \" '",
)

/** To avsnitt med linjeskift, slik saksbehandler skriver dem. */
private val sporingstekst = sporingslinjer.take(2).joinToString("\n") + "\n\n" + sporingslinjer.drop(2).joinToString("\n")

/** Tegn som LaTeX eller PDF-uttrekket bytter til en typografisk variant av det samme tegnet. */
private val typografiskeVarianter = mapOf(
    '’' to '\'',
    '‘' to '\'',
    '”' to '"',
    '“' to '"',
    '˜' to '~',
    'ˆ' to '^',
    '−' to '-',
    '‑' to '-',
)

/**
 * Zero-width space (U+200B). Tegnet er usynlig i PDF-en, men følger med i den uttrukne teksten
 * og må fjernes før sammenligning. Skrevet som escape fordi tegnet ikke synes i editoren.
 */
private const val NULLBREDDE_MELLOMROM = "\u200B"

/** pdf-bygger legger inn usynlige skilletegn og harde mellomrom. */
private fun vask(tekst: String): String =
    normaliser(tekst.replace(NULLBREDDE_MELLOMROM, "").map { typografiskeVarianter[it] ?: it }.joinToString(""))

private fun sporingslinjerFinnesI(pdfTekst: String) {
    val tekst = vask(pdfTekst)
    var fra = 0
    sporingslinjer.forEach { linje ->
        val (merke, tegn) = linje.split(" ").let { it.first() to it.drop(1) }
        val start = tekst.indexOf(merke, fra)
        withClue("$merke mangler eller står i feil rekkefølge") { (start >= 0) shouldBe true }
        val slutt = minOf(tekst.length, start + linje.length + SLINGRINGSMONN)
        var posisjon = start + merke.length
        tegn.forEach { forventet ->
            val treff = tekst.indexOf(forventet, posisjon)
            withClue("«$forventet» mangler etter $merke") { (treff in posisjon until slutt) shouldBe true }
            posisjon = treff + forventet.length
        }
        fra = posisjon
    }
}

/** Plass til ekstra mellomrom eller skilletegn som renderingen legger inn mellom tegnene på en linje. */
private const val SLINGRINGSMONN = 20
