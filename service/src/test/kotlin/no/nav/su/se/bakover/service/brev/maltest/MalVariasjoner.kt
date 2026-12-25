package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.PdfInnhold
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.choice
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

/**
 * Lager varianter av et realistisk eksempel på brevinnhold: ingen, få eller mange elementer.
 *
 * Bare data-klassene i brevmodellen (`dokument.domain`) varieres. Domenetyper som `SøknadInnhold`, `Fnr`
 * og `Saksnummer` beholdes fra eksempelet, fordi de har egne regler som ikke hører hjemme i en maltest.
 * Trenger en mal variasjon inne i en domenetype, gir eksempelet en typet generator i
 * [MalEksempel.ekstraVarianter].
 *
 * - Valgfrie felt blir `null`.
 * - Lister får 0, 1, like mange som i eksempelet eller [MANGE] elementer (gjentatte og varierte kopier).
 * - Lister med enum-verdier, for eksempel avslags- og opphørsgrunner, får andre verdier enn eksempelet.
 *   Fullt innhold tar med alle verdiene, slik at hver gren malen har per verdi blir testet.
 * - Boolske felt og heltall slår av og på innhold (`false`/`true`, `0`/eksempelverdien).
 * - Enum-felt får tilfeldige verdier.
 * - Feltet i [MalEksempel.innsendtTekst] får tekst med avsnitt, linjeskift og spesialtegn. Er teksten
 *   [påkrevd][MalEksempel.innsendtTekstPåkrevd], blir den aldri tom eller blank. Leser malen
 *   [Markdown][Tekstformat.MARKDOWN], får feltet også overskrifter, punktlister og fet skrift.
 * - Andre tekstfelt beholdes, fordi noen av dem har et format malen leser (for eksempel datoer).
 *
 * Felt som er `null` eller tomme lister i eksempelet, kan ikke få innhold. Slike grener må dekkes av et eget
 * eksempel eller en typet generator.
 */
internal enum class Profil {
    /** Alt valgfritt er borte: `null`, tomme lister, `false`, `0` og tom innsendt tekst, eller én linje når den er påkrevd. */
    TOM,

    /** Alt er med: lange lister, `true` og lang innsendt tekst med spesialtegn. */
    FULL,

    /** Hvert felt varieres for seg. */
    TILFELDIG,
}

/** En navngitt variant. Innholdet lages først når testen kjører, slik at en feil havner i riktig test. */
internal class Variant(val navn: String, private val lag: () -> PdfInnhold) {
    val innhold: PdfInnhold get() = lag()
}

/** Grensetilfellene som kjøres én gang hver for alle egenskaper: eksempelet, alt tomt og alt fullt. */
internal fun fasteVarianter(eksempel: MalEksempel<*>): List<Variant> = listOf(
    Variant("eksempel") { eksempel.innhold },
    Variant("tom") { lagVariant(eksempel, Profil.TOM, Random(0)) },
    Variant("full") { lagVariant(eksempel, Profil.FULL, Random(0)) },
)

/** Tilfeldige kombinasjoner, pluss den typede generatoren når eksempelet har en. */
internal fun tilfeldigeVarianter(eksempel: MalEksempel<*>): Arb<PdfInnhold> {
    val generelle = arbitrary { kilde -> lagVariant(eksempel, Profil.TILFELDIG, kilde.random) }
    return eksempel.ekstraVarianter?.let { Arb.choice(generelle, it) } ?: generelle
}

/** Tilfeldige varianter med fast seed, for tregere tester. Samme kode gir alltid de samme variantene. */
internal fun tilfeldigeMedFastSeed(eksempel: MalEksempel<*>, antall: Int): List<Variant> =
    (1..antall).map { seed -> Variant("tilfeldig $seed") { lagVariant(eksempel, Profil.TILFELDIG, Random(seed)) } }

/** Eksempelet der feltet i [MalEksempel.innsendtTekst] har fått [tekst]. */
internal fun medInnsendtTekst(eksempel: MalEksempel<*>, tekst: String): PdfInnhold {
    val felt = requireNotNull(eksempel.innsendtTekst) { "$eksempel har ikke innsendt tekst" }.name
    return byggPå(eksempel.innhold) { parameter, verdi -> if (parameter.name == felt) tekst else verdi }
}

private const val MANGE = 6

private const val VANSKELIGE_TEGN = "æøå ÆØÅ & % $ # _ { } ~ ^ \\ < > « » – \" '"

private val innsendteTekster = listOf(
    "",
    "   ",
    "\n\n",
    "Én linje.",
    "Første linje\nAndre linje",
    "Første avsnitt\n\nAndre avsnitt",
    "Linje med Windows-linjeskift\r\nNeste linje",
    "Slutter med linjeskift\n",
    "Gjentar seg\nGjentar seg",
    "Tegn: $VANSKELIGE_TEGN",
    "Lang tekst " + "ord ".repeat(400),
)

/** Markdown malen formaterer. Overskriftene har alltid tekst under seg, slik saksbehandler skriver dem. */
private val markdowntekster = listOf(
    "# Viktig informasjon\nTekst under hovedoverskriften",
    "## Hva skjer videre\nTekst under underoverskriften",
    "* Første punkt\n* Andre punkt",
    "- Punkt med bindestrek\n- Neste punkt med bindestrek",
    "Tekst med **fet** skrift",
)

private fun lagVariant(eksempel: MalEksempel<*>, profil: Profil, random: Random): PdfInnhold {
    val tekstfelt = eksempel.innsendtTekst?.name
    return byggPå(eksempel.innhold) { parameter, verdi ->
        if (tekstfelt != null && parameter.name == tekstfelt && verdi is String) {
            innsendtTekst(profil, random, påkrevd = eksempel.innsendtTekstPåkrevd, eksempel.innsendtTekstformat)
        } else {
            varierFelt(parameter, verdi, profil, random)
        }
    }
}

private fun varier(verdi: Any, profil: Profil, random: Random): Any {
    if (!erBrevmodell(verdi::class)) return verdi
    return byggPå(verdi) { parameter, feltverdi -> varierFelt(parameter, feltverdi, profil, random) }
}

private fun erBrevmodell(klasse: KClass<*>): Boolean =
    klasse.isData && klasse.qualifiedName?.startsWith("dokument.domain.") == true

/**
 * Bygger en ny instans av samme data-klasse med feltverdier fra [endre]. En feil i konstruktøren stopper testen
 * med type og felt, slik at et gjenbrukt eksempel ikke kan forveksles med en testet variant.
 */
private fun <T : Any> byggPå(verdi: T, endre: (KParameter, Any?) -> Any?): T {
    val klasse = verdi::class
    val konstruktør = checkNotNull(klasse.primaryConstructor) { "${klasse.qualifiedName} mangler primærkonstruktør" }
    val egenskaper = klasse.memberProperties.associateBy { it.name }
    val gamle = mutableMapOf<String, Any?>()
    val argumenter = konstruktør.parameters.associateWith { parameter ->
        val egenskap = checkNotNull(egenskaper[parameter.name]) {
            "${klasse.qualifiedName}.${parameter.name} er ikke en egenskap og kan ikke varieres"
        }
        egenskap.isAccessible = true
        val gammel = egenskap.getter.call(verdi)
        gamle[parameter.name.orEmpty()] = gammel
        endre(parameter, gammel)
    }
    return try {
        konstruktør.isAccessible = true
        konstruktør.callBy(argumenter)
    } catch (feil: Exception) {
        val endret = argumenter.filter { (parameter, ny) -> gamle[parameter.name.orEmpty()] != ny }.keys.map { it.name }
        throw IllegalStateException(
            "Kunne ikke lage variant av ${klasse.qualifiedName}, endrede felt $endret: ${(feil.cause ?: feil).message}",
            feil,
        )
    }
}

private fun varierFelt(parameter: KParameter, verdi: Any?, profil: Profil, random: Random): Any? {
    if (verdi == null) return null
    if (parameter.type.isMarkedNullable && skalFjernes(profil, random)) return null
    return when {
        verdi is Boolean -> when (profil) {
            Profil.TOM -> false
            Profil.FULL -> true
            Profil.TILFELDIG -> random.nextBoolean()
        }

        verdi is Int -> if (skalFjernes(profil, random)) 0 else verdi

        verdi is Long -> if (skalFjernes(profil, random)) 0L else verdi

        verdi is Enum<*> -> if (profil == Profil.TILFELDIG) enumverdier(parameter)?.random(random) ?: verdi else verdi

        verdi is List<*> && parameter.type.classifier == List::class -> varierListe(verdi, profil, random)

        else -> varier(verdi, profil, random)
    }
}

private fun varierListe(liste: List<*>, profil: Profil, random: Random): List<Any?> {
    if (liste.isEmpty()) return liste
    enumverdier(liste)?.let { verdier -> return varierEnumliste(verdier, liste.size, profil, random) }
    val antall = when (profil) {
        Profil.TOM -> 0
        Profil.FULL -> MANGE
        Profil.TILFELDIG -> listOf(0, 1, liste.size, MANGE).random(random)
    }
    return List(antall) { indeks -> liste[indeks % liste.size]?.let { varier(it, profil, random) } }
}

private fun innsendtTekst(profil: Profil, random: Random, påkrevd: Boolean, format: Tekstformat): String {
    val alleTekster = when (format) {
        Tekstformat.REN_TEKST -> innsendteTekster
        Tekstformat.MARKDOWN -> innsendteTekster + markdowntekster
    }
    val tekster = if (påkrevd) alleTekster.filter { it.isNotBlank() } else alleTekster
    return when (profil) {
        Profil.TOM -> tekster.minBy { it.length }
        Profil.FULL -> tekster.filter { it.isNotBlank() }.joinToString("\n\n")
        Profil.TILFELDIG -> tekster.random(random)
    }
}

private fun skalFjernes(profil: Profil, random: Random): Boolean = when (profil) {
    Profil.TOM -> true
    Profil.FULL -> false
    Profil.TILFELDIG -> random.nextInt(3) == 0
}

private fun enumverdier(parameter: KParameter): Array<out Any>? =
    (parameter.type.classifier as? KClass<*>)?.java?.enumConstants

/** Alle verdiene til enumen listen består av, eller `null` når listen ikke bare har verdier fra én enum. */
private fun enumverdier(liste: List<*>): List<Any>? {
    val klasse = enumklasse(liste.first()) ?: return null
    if (liste.any { enumklasse(it) != klasse }) return null
    return klasse.enumConstants.toList()
}

/** En enum-verdi med egen kropp er en anonym subklasse. Verdiene finnes på enum-klassen over den. */
private fun enumklasse(verdi: Any?): Class<*>? =
    (verdi as? Enum<*>)?.javaClass?.let { if (it.isEnum) it else it.superclass }

/**
 * Enum-verdier er ikke data-klasser og kan ikke varieres felt for felt, så listen får andre verdier i stedet.
 * Hver verdi står bare én gang, slik som i domenet.
 */
private fun varierEnumliste(verdier: List<Any>, eksempelantall: Int, profil: Profil, random: Random): List<Any> =
    when (profil) {
        Profil.TOM -> emptyList()
        Profil.FULL -> verdier
        Profil.TILFELDIG -> verdier.shuffled(random).take(listOf(0, 1, eksempelantall, MANGE).random(random))
    }
