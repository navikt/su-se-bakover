package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.brev.brevbaker.document.DocumentSaksnummer
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.Saksinformasjon
import no.nav.brev.brevbaker.markup.Signatur
import no.nav.brev.brevbaker.markup.outline.Block
import no.nav.brev.brevbaker.markup.outline.Text

// Hjelpefunksjoner for å lese markup-treet som en mal bygger.

internal fun bestillingFor(innhold: PdfInnhold): PdfBestilling = innhold.lagPdfBestilling()

/** Det klienten sender til pdf-bygger. */
internal fun PdfBestilling.forespørsel(): Any = when (this) {
    is PdfBestilling.Brev -> request
    is PdfBestilling.Dokument -> request
}

/** Blokkene på øverste nivå, inkludert vedleggene i et brev. */
internal fun PdfBestilling.toppblokker(): List<Block> = when (this) {
    is PdfBestilling.Brev -> request.letterMarkup.blocks + request.attachments.flatMap { it.blocks }
    is PdfBestilling.Dokument -> request.document.blocks
}

/** Hovedtittelen: `title1` i et brev, tittelen i et dokument. */
internal fun PdfBestilling.tittel(): String = when (this) {
    is PdfBestilling.Brev -> request.letterMarkup.title1.somTekst()
    is PdfBestilling.Dokument -> normaliser(request.document.tittel)
}

/** Titlene på vedleggene, i rekkefølge. Et dokument har ingen vedlegg. */
internal fun PdfBestilling.vedleggstitler(): List<String> = when (this) {
    is PdfBestilling.Brev -> request.attachments.map { it.title1.somTekst() }
    is PdfBestilling.Dokument -> emptyList()
}

/** Teksten i hvert avsnitt på øverste nivå, inkludert vedleggene, med normaliserte mellomrom. */
internal fun PdfBestilling.avsnitt(): List<String> =
    toppblokker().filterIsInstance<Block.Paragraph>().map { it.content.somTekst() }

/** Det ene avsnittet som inneholder [utdrag]. Feiler hvis det er null eller flere. */
internal fun PdfBestilling.avsnittMed(utdrag: String): String =
    avsnitt().filter { it.contains(utdrag) }.singleOrNull()
        ?: throw AssertionError("Forventet ett avsnitt med «$utdrag», fant ${avsnitt().count { it.contains(utdrag) }}")

/** Cellene i hver tabellrad, med normaliserte mellomrom. */
internal fun PdfBestilling.tabellrader(): List<List<String>> =
    toppblokker().filterIsInstance<Block.Table>().flatMap { tabell ->
        tabell.rows.map { rad -> rad.cells.map { it.content.somTekst() } }
    }

/** All synlig tekst: titler, avsnitt, punkter, tabelloverskrifter, tabellceller og skjemaspørsmål. Linjeskift er utelatt. */
internal fun PdfBestilling.alleTekster(): List<String> {
    val titler = when (this) {
        is PdfBestilling.Brev ->
            (request.letterMarkup.title1 + request.attachments.flatMap { it.title1 }).synligTekst()

        is PdfBestilling.Dokument -> listOf(request.document.tittel)
    }
    return titler + toppblokker().flatMap { teksterI(it) }
}

/** All synlig tekst som én streng med normaliserte mellomrom, i rekkefølgen den står i brevet. */
internal fun PdfBestilling.tekst(): String = normaliser(alleTekster().joinToString(" "))

private val mellomrom = Regex("""[\s\p{Z}]+""")

/** Slår sammen alle typer mellomrom, også hardt mellomrom i beløp, til ett vanlig mellomrom. */
internal fun normaliser(tekst: String): String = tekst.replace(mellomrom, " ").trim()

private fun teksterI(blokk: Block): List<String> {
    val tekster = mutableListOf<Text>()
    if (blokk is Markup.TextContainer) tekster += blokk.content
    if (blokk is Block.ItemList) blokk.items.forEach { tekster += it.content }
    if (blokk is Block.NumberedList) blokk.items.forEach { tekster += it.content }
    if (blokk is Block.Table) {
        blokk.header.colSpec.forEach { kolonne -> tekster += kolonne.content }
        blokk.rows.forEach { rad -> rad.cells.forEach { tekster += it.content } }
    }
    if (blokk is Block.FormChoice) tekster += blokk.prompt
    return tekster.synligTekst()
}

private fun List<Text>.synligTekst(): List<String> = filterNot { it is Text.NewLine }.map { it.text }

/** Tekstbitene slik de leses: linjeskift blir mellomrom, og mellomrom normaliseres. */
private fun List<Text>.somTekst(): String = normaliser(joinToString("") { if (it is Text.NewLine) " " else it.text })

/**
 * Tomme strukturer og linjeskift som ikke hører hjemme. Én tekstlinje per problem.
 *
 * - Avsnitt, overskrifter og punkter skal ha synlig tekst.
 * - Lister skal ha punkter, og tabeller skal ha rader.
 * - Et linjeskift skal ikke stå først eller sist i et avsnitt, en overskrift eller et punkt.
 *
 * Tomme tabellceller er lov.
 */
internal fun PdfBestilling.blokkproblemer(): List<String> = toppblokker().flatMap { blokkproblemer(it) }

private fun blokkproblemer(blokk: Block): List<String> = buildList {
    val navn = blokk.type.name
    if (blokk is Markup.TextContainer) addAll(tekstproblemer(navn, blokk.content))
    if (blokk is Block.ItemList) {
        if (blokk.items.isEmpty()) add("$navn uten punkter")
        blokk.items.forEach { addAll(tekstproblemer("punkt i $navn", it.content)) }
    }
    if (blokk is Block.NumberedList) {
        if (blokk.items.isEmpty()) add("$navn uten punkter")
        blokk.items.forEach { addAll(tekstproblemer("punkt i $navn", it.content)) }
    }
    if (blokk is Block.Table && blokk.rows.isEmpty()) add("$navn uten rader")
}

/**
 * Overskrifter som ikke har noe innhold under seg: neste blokk er en overskrift på samme eller høyere nivå,
 * eller overskriften står sist i brevet, dokumentet eller vedlegget. Returnerer teksten i overskriftene.
 */
internal fun PdfBestilling.overskrifterUtenInnhold(): List<String> = blokklister().flatMap { blokker ->
    blokker.mapIndexedNotNull { indeks, blokk ->
        val nivå = overskriftsnivå(blokk) ?: return@mapIndexedNotNull null
        val nesteNivå = blokker.getOrNull(indeks + 1)?.let { overskriftsnivå(it) ?: Int.MAX_VALUE }
        if (nesteNivå == null || nesteNivå <= nivå) {
            (blokk as? Markup.TextContainer)?.content?.somTekst() ?: blokk.type.name
        } else {
            null
        }
    }
}

/** Hovedteksten og hvert vedlegg hver for seg, slik at en overskrift sist i hovedteksten ikke låner innhold. */
private fun PdfBestilling.blokklister(): List<List<Block>> = when (this) {
    is PdfBestilling.Brev -> listOf(request.letterMarkup.blocks) + request.attachments.map { it.blocks }
    is PdfBestilling.Dokument -> listOf(request.document.blocks)
}

private fun overskriftsnivå(blokk: Block): Int? = when (blokk) {
    is Block.Title2 -> 2
    is Block.Title3 -> 3
    is Block.Title4 -> 4
    else -> null
}

private fun tekstproblemer(hva: String, innhold: List<Text>): List<String> {
    val meningsfullt = innhold.filterNot { it !is Text.NewLine && it.text.isBlank() }
    return buildList {
        if (meningsfullt.none { it !is Text.NewLine }) add("$hva uten synlig tekst")
        if (meningsfullt.firstOrNull() is Text.NewLine) add("$hva starter med linjeskift")
        if (meningsfullt.lastOrNull() is Text.NewLine) add("$hva slutter med linjeskift")
    }
}

/**
 * Navnene i signaturfeltet til et brev: saksbehandler og eventuelt attestant. Signaturen er ikke en del av
 * [tekst]. Dokumenter har ikke signaturfelt, men signeres i teksten med `hilsen()`.
 */
internal fun PdfBestilling.signerende(): List<String> = when (this) {
    is PdfBestilling.Brev -> {
        val signatur: Any? = request.letterMarkup.signatur
        (signatur as? Signatur)?.saksbehandlerSignatur.let {
            listOfNotNull(it?.saksbehandlerNavn, it?.attesterendeSaksbehandlerNavn)
        }
    }

    is PdfBestilling.Dokument -> throw AssertionError("Dokumenter har ikke signaturfelt, se avsnittet fra hilsen()")
}

/** Navn, fødselsnummer og saksnummer slik de havner i topptekst eller saksinformasjon. */
internal data class Saksinfo(
    val navn: String?,
    val fødselsnummer: String?,
    val saksnummer: String?,
)

internal fun PdfBestilling.saksinfo(): Saksinfo = when (this) {
    is PdfBestilling.Brev -> {
        val saksinformasjon: Any? = request.letterMarkup.saksinformasjon
        (saksinformasjon as? Saksinformasjon)?.let {
            Saksinfo(
                navn = it.gjelderNavn,
                fødselsnummer = verdiAv(it.gjelderPersonidentifikator),
                saksnummer = verdiAv(it.saksnummer),
            )
        } ?: Saksinfo(navn = null, fødselsnummer = null, saksnummer = null)
    }

    is PdfBestilling.Dokument -> {
        val saksnummer: Any? = request.document.saksnummer
        Saksinfo(
            navn = request.document.gjelderNavn,
            fødselsnummer = null,
            saksnummer = (saksnummer as? DocumentSaksnummer)?.let { verdiAv(it.saksnummer) },
        )
    }
}

/** Pakker ut value-klassene i markup-modellen uten å anta om de er nullable. */
private fun verdiAv(verdi: Any?): String? = when (verdi) {
    is Markup.Personidentifikator -> verdi.value
    is Markup.Saksnummer -> verdi.value
    is String -> verdi
    else -> null
}
