package dokument.domain.generer.bygger

import dokument.domain.generer.bygger.LagPdfBestilling.dokument
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.outline.Block
import no.nav.brev.brevbaker.markup.outline.Text
import no.nav.brev.brevbaker.markup.outline.Text.FontType.BOLD
import no.nav.brev.brevbaker.markup.outline.Text.FontType.PLAIN
import org.junit.jupiter.api.Assertions.assertInstanceOf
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

    @Test
    fun `riktekst gir overskrifter, avsnitt og punktliste i samme rekkefølge`() {
        val hovedoverskrift = "Innledning"
        val underoverskrift = "Neste steg"
        val innledning = "Viktig: "
        val frist = "fire uker"
        val førstePunkt = "Send skjemaet"
        val andrePunkt = "Legg ved dokumentasjon"
        val blokker = blokkerFraRiktekst(
            """
            # $hovedoverskrift

            $innledning**$frist**.

            ## $underoverskrift

            - $førstePunkt
            - __${andrePunkt}__
            """.trimIndent(),
        )

        blokker.size shouldBe 4
        assertInstanceOf(Block.Title2::class.java, blokker[0]).content.single().text shouldBe hovedoverskrift
        assertInstanceOf(Block.Paragraph::class.java, blokker[1]).content.map { it.text to it.fontType } shouldBe
            listOf(innledning to PLAIN, frist to BOLD, "." to PLAIN)
        assertInstanceOf(Block.Title3::class.java, blokker[2]).content.single().text shouldBe underoverskrift
        assertInstanceOf(Block.ItemList::class.java, blokker[3]).items.map { punkt ->
            punkt.content.map { it.text to it.fontType }
        } shouldBe listOf(listOf(førstePunkt to PLAIN), listOf(andrePunkt to BOLD))
    }

    @Test
    fun `ustøttet blokksyntaks beholdes som ren tekst inkludert linjeskift`() {
        val ustøttedeBlokker = listOf(
            "### Overskrift",
            "1. Nummerert punkt",
            "```\n**Kode**\n```",
            "<div>**HTML**</div>",
            "- Ytre punkt\n  - Nøstet punkt",
            "[kilde]: https://www.nav.no",
        )
        val blokker = blokkerFraRiktekst(ustøttedeBlokker.joinToString("\r\n\r\n"))

        blokker.map { blokk ->
            val tekster = assertInstanceOf(Block.Paragraph::class.java, blokk).content
            tekster.all { it.fontType == PLAIN } shouldBe true
            tekster.somTekst()
        } shouldBe ustøttedeBlokker
    }

    @Test
    fun `ustøttet syntaks midt i et avsnitt beholdes som vanlig tekst`() {
        val markdown = "Norsk tekst: *kursiv*, `**kode**`, [lenke](javascript:void(0)) og <em>HTML</em>."
        val avsnitt = assertInstanceOf(Block.Paragraph::class.java, blokkerFraRiktekst(markdown).single())

        avsnitt.content.somTekst() shouldBe markdown
        avsnitt.content.all { it.fontType == PLAIN } shouldBe true
    }

    @Test
    fun `blank riktekst gir ingen blokker og lange blokksitater beholdes som tekst`() {
        blokkerFraRiktekst(" \t\r\n").shouldBeEmpty()

        val markdown = "> ".repeat(128) + "Æøå 🙂 ".repeat(1024).trimEnd()
        val avsnitt = assertInstanceOf(Block.Paragraph::class.java, blokkerFraRiktekst(markdown).single())

        avsnitt.content.somTekst() shouldBe markdown
    }

    private fun blokkerFraRiktekst(markdown: String): List<Block> = dokument("Tittel") {
        paragraph("Før riktekst")
        riktekst(markdown)
    }.request.document.blocks.drop(1)

    private fun List<Text>.somTekst(): String = joinToString("") { if (it is Text.NewLine) "\n" else it.text }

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
            .map { avsnitt -> avsnitt.content.somTekst() }
}
