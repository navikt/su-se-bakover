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
 * @property ekstraVarianter typet generator for grener eksempelet låser fast, for eksempel boforhold i søknad.
 *   Den generelle generatoren kan bare variere det eksempelet allerede har: `null` og tomme lister forblir tomme.
 */
internal class MalEksempel<T : PdfInnhold>(
    val navn: String,
    val innhold: T,
    private val type: KClass<T>,
    private val saksinfo: (T) -> PersonaliaPdfInnhold?,
    val innsendtTekst: KProperty1<T, String?>?,
    val ekstraVarianter: Arb<T>?,
) {
    fun forventetSaksinfo(variant: PdfInnhold): PersonaliaPdfInnhold? = saksinfo(type.cast(variant))

    fun innsendtTekstI(variant: PdfInnhold): String? = innsendtTekst?.get(type.cast(variant))

    override fun toString(): String = navn
}

internal inline fun <reified T : PdfInnhold> malEksempel(
    navn: String,
    innhold: T,
    noinline saksinfo: (T) -> PersonaliaPdfInnhold?,
    innsendtTekst: KProperty1<T, String?>? = null,
    ekstraVarianter: Arb<T>? = null,
): MalEksempel<T> = MalEksempel(navn, innhold, T::class, saksinfo, innsendtTekst, ekstraVarianter)
