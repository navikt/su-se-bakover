package dokument.domain.generer.bygger

import no.nav.brev.brevbaker.markup.dsl.item
import no.nav.brev.brevbaker.markup.dsl.itemList
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.brev.brevbaker.markup.dsl.title3
import no.nav.brev.brevbaker.markup.outline.Text.FontType
import org.commonmark.node.BulletList
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.Node
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser

/** Gjengir avsnitt, H1/H2, enkle punktlister og fet skrift. Ustøttet syntaks vises som tekst. */
fun Innhold.riktekst(markdown: String) {
    val kilde = markdown.normaliserLinjeskift().replace('\r', '\n')
    MarkdownTilPdf(kilde).leggTilI(this)
}

private class MarkdownTilPdf(val kilde: String) {
    fun leggTilI(innhold: Innhold) = with(innhold) {
        markdownParser.parse(kilde).barn().forEach { blokk ->
            when (blokk) {
                is Heading -> leggTilOverskrift(blokk)
                is Paragraph -> paragraph { markdownTekst(blokk) }
                is BulletList -> {
                    val punkter = blokk.barn().map { it.firstChild as? Paragraph }.toList()
                    if (punkter.isNotEmpty() && punkter.all { it != null && it.next == null }) {
                        itemList {
                            punkter.filterNotNull().forEach { punkt -> item { markdownTekst(punkt) } }
                        }
                    } else {
                        paragraph { linjer(originaltekst(blokk)) }
                    }
                }
                else -> paragraph { linjer(originaltekst(blokk)) }
            }
        }
    }

    private fun Innhold.leggTilOverskrift(overskrift: Heading) {
        val tittel = buildString {
            tekstbiter(overskrift) { tekst, _ -> append(tekst.replace('\n', ' ')) }
        }
        when {
            tittel.isNotBlank() && overskrift.level == 1 -> title2(tittel)
            tittel.isNotBlank() && overskrift.level == 2 -> title3(tittel)
            else -> paragraph { linjer(originaltekst(overskrift)) }
        }
    }

    private fun TekstInnhold.markdownTekst(blokk: Node) {
        tekstbiter(blokk) { tekst, font ->
            if (tekst == "\n") newLine() else linjer(tekst, font)
        }
    }

    private fun tekstbiter(blokk: Node, leggTil: (String, FontType) -> Unit) {
        val gjenstående = ArrayDeque<Pair<Node, FontType>>()
        blokk.firstChild?.let { gjenstående.addLast(it to FontType.PLAIN) }
        while (gjenstående.isNotEmpty()) {
            val (node, font) = gjenstående.removeLast()
            node.next?.let { gjenstående.addLast(it to font) }
            when (node) {
                is Text -> leggTil(node.literal, font)
                is StrongEmphasis -> node.firstChild?.let { gjenstående.addLast(it to FontType.BOLD) }
                is SoftLineBreak, is HardLineBreak -> leggTil("\n", font)
                else -> leggTil(originaltekst(node), FontType.PLAIN)
            }
        }
    }

    private fun originaltekst(node: Node): String {
        val spenn = node.sourceSpans
        val første = spenn.firstOrNull() ?: return ""
        val siste = spenn.last()
        return kilde.substring(første.inputIndex, siste.inputIndex + siste.length)
    }

    private fun Node.barn(): Sequence<Node> = generateSequence(firstChild) { it.next }
}

private val markdownParser = Parser.builder()
    .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
    .build()
