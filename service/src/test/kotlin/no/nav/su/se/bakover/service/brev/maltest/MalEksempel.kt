package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import io.kotest.property.Arb
import kotlin.reflect.KClass
import kotlin.reflect.KProperty1
import kotlin.reflect.full.cast

/**
 * Et realistisk eksempel på innholdet til én mal, med det testene skal kunne forvente av malen.
 *
 * Forventningene er typede, slik at de felles egenskapene kan skrives én gang uten å gjette ut fra feltnavn:
 *
 * @property saksinfo personalia som skal stå i topptekst eller saksinformasjon. `null` betyr at malen bevisst
 *   ikke viser saksinformasjon (søknad, kontrollnotat og skattegrunnlag).
 * @property innsendtTekst feltet med tekst som saksbehandler eller veileder har skrevet, og som skal være synlig
 *   i brevet. Generatoren varierer akkurat dette feltet med linjeskift, avsnitt og spesialtegn.
 * @property innsendtTekstPåkrevd at teksten valideres før brevet lages, slik at den aldri er tom eller blank når
 *   malen får den. Generatoren gir da bare tekst med innhold. Sett den bare når valideringen faktisk finnes.
 * @property innsendtTekstformat hvordan malen leser den innsendte teksten. Ved [Tekstformat.MARKDOWN] får
 *   generatoren også Markdown, og forventningene sammenlignes med teksten som skal være synlig i brevet.
 * @property ekstraVarianter typet generator for grener eksempelet låser fast, for eksempel boforhold i søknad.
 *   Den generelle generatoren kan bare variere det eksempelet allerede har: `null` og tomme lister forblir tomme.
 */
internal class MalEksempel<T : PdfInnhold>(
    val navn: String,
    val innhold: T,
    private val type: KClass<T>,
    private val saksinfo: (T) -> PersonaliaPdfInnhold?,
    val innsendtTekst: KProperty1<T, String?>?,
    val innsendtTekstPåkrevd: Boolean,
    val innsendtTekstformat: Tekstformat,
    val ekstraVarianter: Arb<T>?,
) {
    fun forventetSaksinfo(variant: PdfInnhold): PersonaliaPdfInnhold? = saksinfo(type.cast(variant))

    fun innsendtTekstI(variant: PdfInnhold): String? = innsendtTekst?.get(type.cast(variant))

    override fun toString(): String = navn
}

/** Formatet saksbehandlers tekst har når malen får den. */
internal enum class Tekstformat {
    /** Teksten vises som den er. Blanke linjer skiller avsnitt. */
    REN_TEKST,

    /** CommonMark: `#` og `##` gir overskrifter, `*` og `-` gir punktliste og `**` gir fet skrift. */
    MARKDOWN,
}

/** ASCII-tegnene CommonMark lar saksbehandler skrive som vanlig tekst med `\` foran. */
private val asciiSkilletegn = Regex("""[!-/:-@\[-`{-~]""")
private val overskriftsmerke = Regex("""^#{1,2}\s+""")
private val punktmerke = Regex("""^[*+-]\s+""")
private val fetMerke = Regex("""\*\*|__""")

/**
 * [synligTekst] skrevet slik saksbehandler må skrive den for at tegnene skal vises som de er.
 * Markdown tolker blant annet `\` sist på en linje som linjeskift, så tegnene må escapes.
 */
internal fun Tekstformat.somInnsendtTekst(synligTekst: String): String = when (this) {
    Tekstformat.REN_TEKST -> synligTekst
    Tekstformat.MARKDOWN -> synligTekst.replace(asciiSkilletegn) { "\\${it.value}" }
}

/**
 * Den synlige teksten i én linje av [innsendt] tekst. Ved Markdown fjernes merkene for overskrift, punkt og
 * fet skrift. Forventningen dekker bare Markdown-syntaksen generatoren og eksemplene bruker.
 */
internal fun Tekstformat.synligLinje(innsendt: String): String = when (this) {
    Tekstformat.REN_TEKST -> innsendt
    Tekstformat.MARKDOWN -> innsendt.trim()
        .replace(overskriftsmerke, "")
        .replace(punktmerke, "")
        .replace(fetMerke, "")
}

internal inline fun <reified T : PdfInnhold> malEksempel(
    navn: String,
    innhold: T,
    noinline saksinfo: (T) -> PersonaliaPdfInnhold?,
    innsendtTekst: KProperty1<T, String?>? = null,
    innsendtTekstPåkrevd: Boolean = false,
    innsendtTekstformat: Tekstformat = Tekstformat.REN_TEKST,
    ekstraVarianter: Arb<T>? = null,
): MalEksempel<T> {
    require(!innsendtTekstPåkrevd || innsendtTekst != null) { "$navn: påkrevd innsendt tekst må ha et felt" }
    require(innsendtTekstformat == Tekstformat.REN_TEKST || innsendtTekst != null) {
        "$navn: tekstformat for innsendt tekst må ha et felt"
    }
    return MalEksempel(
        navn = navn,
        innhold = innhold,
        type = T::class,
        saksinfo = saksinfo,
        innsendtTekst = innsendtTekst,
        innsendtTekstPåkrevd = innsendtTekstPåkrevd,
        innsendtTekstformat = innsendtTekstformat,
        ekstraVarianter = ekstraVarianter,
    )
}
