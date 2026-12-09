package dokument.domain.generer.bygger

import dokument.domain.generer.bygger.LagPdfBestilling.dokument
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.outline.Block
import no.nav.brev.brevbaker.markup.outline.Text
import org.junit.jupiter.api.Test

internal class PdfByggerFellesTest {

    @Test
    fun `blank fritekst gir ingen avsnitt`() {
        avsnittFra("").shouldBeEmpty()
        avsnittFra(" \n\t\r\n \n").shouldBeEmpty()
    }

    @Test
    fun `blanke linjer skiller avsnitt, og avsnittene starter og slutter ikke med linjeskift`() {
        avsnittFra("\n\nFørste\r\nlinje\n \t\n\n\nAndre\n") shouldBe listOf("Første\nlinje", "Andre")
    }

    /**
     * Avsnittene `fritekst` lager, med linjeskift gjengitt som `\n`.
     * Et dokument må ha innhold, så et fast avsnitt legges først og fjernes igjen.
     */
    private fun avsnittFra(fritekst: String): List<String> =
        dokument("tittel") {
            paragraph("Før fritekst")
            fritekst(fritekst)
        }
            .request.document.blocks
            .drop(1)
            .filterIsInstance<Block.Paragraph>()
            .map { avsnitt -> avsnitt.content.joinToString("") { if (it is Text.NewLine) "\n" else it.text } }
}
