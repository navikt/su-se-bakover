package dokument.domain.generer.bygger

import dokument.domain.generer.PersonaliaPdfInnhold
import no.nav.brev.brevbaker.markup.dsl.item
import no.nav.brev.brevbaker.markup.dsl.itemList
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.brev.brevbaker.markup.dsl.title3
import no.nav.brev.brevbaker.markup.outline.Text.FontType
import no.nav.su.se.bakover.common.domain.sak.Sakstype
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

const val AVSENDERENHET = "Nav Familie- og pensjonsytelser Ålesund"

fun telefonnummer(sakstype: Sakstype): String = if (sakstype == Sakstype.ALDER) "55 55 33 34" else "55 55 33 33"

fun personaliaNavn(personalia: PersonaliaPdfInnhold): String =
    "${personalia.fornavn} ${personalia.etternavn}".trim()

/**
 * Saksbehandlers fritekst som avsnitt. En eller flere blanke linjer skiller avsnitt.
 * Blank fritekst gir ingen avsnitt, og et avsnitt starter eller slutter aldri med linjeskift.
 */
fun Innhold.fritekst(verdi: String) {
    verdi.normaliserLinjeskift()
        .split(Regex("""\n\s*\n"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { avsnitt -> paragraph { linjer(avsnitt) } }
}

fun TekstInnhold.fritekstUtenAvsnitt(verdi: String) {
    linjer(verdi.normaliserLinjeskift())
}

fun TekstInnhold.linjer(tekst: String, font: FontType = FontType.PLAIN) {
    tekst.split("\n").forEachIndexed { indeks, linje ->
        if (indeks > 0) newLine()
        text(linje, font)
    }
}

fun String.normaliserLinjeskift() = replace("\r\n", "\n")

fun Innhold.postadresse(forenklet: Boolean = false) {
    paragraph {
        if (!forenklet) {
            text("Postadresse:")
            newLine()
        }
        text("Nav Skanning")
        newLine()
        text("Postboks 1402")
        newLine()
        text("0109 OSLO")
        newLine()
        text("Norge / Norway")
    }
    if (!forenklet) paragraph("Oppgi fødselsnummer ved henvendelser til oss.")
}

fun Innhold.fellesKlageinfo(sakstype: Sakstype, ekstraVedtaksInfoForKlage: String? = null, dødsbo: Boolean = false) {
    if (dødsbo) {
        title2("Boet har rett til å klage")
        paragraph(
            "Boet kan klage innen 6 uker fra den datoen boet mottok vedtaket. Boet finner skjema og informasjon på www.nav.no/klage.",
        )
        paragraph("Klagen kan sendes digitalt via innlogging på nettsiden vår www.nav.no, eller i posten. ")
    } else {
        title2("Du har rett til å klage")
        paragraph("Du kan klage innen 6 uker fra den datoen du mottok vedtaket. Du finner skjema og informasjon på www.nav.no/klage.")
    }
    // TODO: PdfBygger ryddejobb.
    ekstraVedtaksInfoForKlage?.let {
        paragraph(it)
    }
    rettTilInnsyn(dødsbo)
    harDuSpørsmål(sakstype, dødsbo)
}

fun Innhold.rettTilInnsyn(dødsbo: Boolean) {
    if (dødsbo) {
        title2("Boet har rett til innsyn")
        paragraph("På www.nav.no/minside kan boet se dokumentene i saken til den avdøde.")
    } else {
        title2("Du har rett til innsyn")
        paragraph("På www.nav.no/minside kan du se dokumentene i saken din.")
    }
}

fun Innhold.harDuSpørsmål(sakstype: Sakstype, dødsbo: Boolean = false) {
    if (dødsbo) {
        title2("Har boet spørsmål?")
        paragraph("Boet finner nyttig informasjon på www.nav.no")
        paragraph(
            "Hvis boet ikke finner svar på spørsmålet, kontakt oss gjerne via kanalene som oppgis på www.nav.no/kontaktoss. ",
        )
        paragraph("Boet kan også kontakte oss på ${telefonnummer(sakstype)}.")
    } else {
        title2("Har du spørsmål?")
        paragraph(
            "Du finner nyttig informasjon på " +
                if (sakstype == Sakstype.ALDER) "www.nav.no/supplerende-stonad-over-67." else "www.nav.no/supplerende-stonad-flyktninger.",
        )
        paragraph("Du kan også kontakte oss på ${telefonnummer(sakstype)}.")
    }
    postadresse()
}

fun Innhold.punktliste(vararg punkter: String) = punktliste(punkter.map { listOf(it) })

fun Innhold.punktliste(punkter: List<List<String>>) {
    if (punkter.isEmpty()) return
    itemList {
        punkter.forEach { avsnitt ->
            item {
                avsnitt.forEachIndexed { indeks, tekst ->
                    if (indeks > 0) newLine()
                    text(tekst)
                }
            }
        }
    }
}

fun forsideEttersendelse(sakstype: Sakstype) = when (sakstype) {
    Sakstype.ALDER -> "(Ettersendelse til Søknad om supplerende stønad til ufør flyktning)"
    Sakstype.UFØRE -> "(Ettersendelse til Søknad om supplerende stønad til personer med kort botid i Norge)"
}
