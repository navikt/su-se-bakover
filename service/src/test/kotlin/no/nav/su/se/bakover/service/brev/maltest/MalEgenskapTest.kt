package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.KlagePdfInnhold
import dokument.domain.generer.bygger.maler.SøknadPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import io.github.classgraph.ClassGraph
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.DynamicContainer
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import kotlin.reflect.KClass

/**
 * Egenskapstester for alle brevmaler, på markup-treet og uten Docker. Testene sjekker ikke ordlyd, den er
 * godkjent faglig. De sjekker egenskaper som skal gjelde uansett innhold.
 *
 * Hver egenskap kjøres først på grensetilfellene (eksempelet, alt tomt og alt fullt), deretter på
 * [ANTALL_TILFELDIGE] tilfeldige kombinasjoner. Feiler en tilfeldig kombinasjon, skriver kotest ut seed-verdien,
 * slik at den kan gjenskapes.
 *
 * Det mottakeren får beskjed om (utfall, beløp, vedlegg), testes i egne funksjonstester per mal.
 */
internal class MalEgenskapTest {

    @TestFactory
    fun `alle maler har de generelle egenskapene`(): List<DynamicContainer> =
        malEksempler.map { eksempel ->
            DynamicContainer.dynamicContainer(
                eksempel.navn,
                malEgenskaper.map { egenskap ->
                    DynamicContainer.dynamicContainer(
                        egenskap.navn,
                        fasteVarianter(eksempel).map { variant ->
                            DynamicTest.dynamicTest(variant.navn) { egenskap.sjekk(eksempel, variant.innhold) }
                        } + DynamicTest.dynamicTest("tilfeldige") {
                            runBlocking {
                                checkAll(ANTALL_TILFELDIGE, tilfeldigeVarianter(eksempel)) { innhold ->
                                    egenskap.sjekk(eksempel, innhold)
                                }
                            }
                        },
                    )
                },
            )
        }

    /**
     * Viser hvert kjent avvik som en hoppet test med begrunnelse. Finnes ikke avviket lenger, blir testen rød,
     * slik at det fjernes fra [kjenteAvvik].
     */
    @TestFactory
    fun `kjente avvik`(): List<DynamicTest> = kjenteAvvik.map { avvik ->
        DynamicTest.dynamicTest("${avvik.mal.simpleName}: «${avvik.overskrift}»") {
            val eksempler = malEksempler.filter { it.innhold::class == avvik.mal }
            withClue("Fant ingen eksempler for ${avvik.mal.simpleName}") { eksempler.shouldNotBeEmpty() }
            val finnes = eksempler.flatMap { avviksvarianter(it) }
                .any { avvik.overskrift in bestillingFor(it).overskrifterUtenInnhold() }
            withClue("Avviket finnes ikke lenger. Fjern det fra kjenteAvvik.") { finnes shouldBe true }
            Assumptions.abort<Unit>("Kjent avvik: ${avvik.begrunnelse}")
        }
    }

    /** De faste variantene, og eksempelet med tom og blank innsendt tekst. */
    private fun avviksvarianter(eksempel: MalEksempel<*>): List<PdfInnhold> =
        fasteVarianter(eksempel).map { it.innhold } +
            listOf("", "   ").filter { eksempel.innsendtTekst != null }.map { medInnsendtTekst(eksempel, it) }

    @Test
    fun `alle maler og funksjonelle varianter har et eksempel`() {
        val dekket = malEksempler.map { dekning(it.innhold) }.toSet()
        (påkrevdDekning() - dekket).shouldBeEmpty()
    }

    /** En mal, eventuelt avgrenset til en variant som gir mottakeren et vesentlig annet brev. */
    private data class Dekning(
        val mal: KClass<*>,
        val sakstype: Sakstype? = null,
        val dødsbo: Boolean? = null,
        val skalTilbakekreve: Boolean? = null,
    )

    private fun dekning(innhold: PdfInnhold): Dekning {
        val mal = innhold::class
        return when (innhold) {
            is SøknadPdfInnhold -> Dekning(mal, sakstype = innhold.sakstype)
            is ForhåndsvarselTilbakekrevingPdfInnhold -> Dekning(mal, dødsbo = innhold.dødsbo)
            is VedtaksbrevTilbakekrevingsbehandlingPdfInnhold ->
                Dekning(mal, dødsbo = innhold.dødsbo, skalTilbakekreve = innhold.skalTilbakekreve)

            is KlagePdfInnhold.Oppretthold -> Dekning(mal, dødsbo = innhold.dødsbo)
            is KlagePdfInnhold.Avvist -> Dekning(mal, dødsbo = innhold.dødsbo)
            else -> Dekning(mal)
        }
    }

    /**
     * Alle konkrete [PdfInnhold]-klasser i [MALPAKKE], og de funksjonelle variantene som deler klasse.
     * En ny mal eller variant uten eksempel gjør testen rød.
     */
    private fun påkrevdDekning(): Set<Dekning> {
        val varianter: Map<KClass<*>, List<Dekning>> = mapOf(
            SøknadPdfInnhold::class to Sakstype.entries.map {
                Dekning(SøknadPdfInnhold::class, sakstype = it)
            },
            ForhåndsvarselTilbakekrevingPdfInnhold::class to listOf(false, true).map {
                Dekning(ForhåndsvarselTilbakekrevingPdfInnhold::class, dødsbo = it)
            },
            VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class to listOf(
                Dekning(VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class, dødsbo = false, skalTilbakekreve = true),
                Dekning(VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class, dødsbo = false, skalTilbakekreve = false),
                Dekning(VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class, dødsbo = true, skalTilbakekreve = true),
            ),
            KlagePdfInnhold.Oppretthold::class to listOf(false, true).map {
                Dekning(KlagePdfInnhold.Oppretthold::class, dødsbo = it)
            },
            KlagePdfInnhold.Avvist::class to listOf(false, true).map {
                Dekning(KlagePdfInnhold.Avvist::class, dødsbo = it)
            },
        )
        return alleMaler().flatMap { varianter[it] ?: listOf(Dekning(it)) }.toSet()
    }

    /** [PdfInnhold] er ikke sealed, så malene finnes ved å skanne pakken der de bor. */
    private fun alleMaler(): Set<KClass<*>> =
        ClassGraph().enableClassInfo().acceptPackages(MALPAKKE).scan().use { skann ->
            skann.getClassesImplementing(PdfInnhold::class.java)
                .filter { !it.isInterface && !it.isAbstract }
                .map { it.loadClass().kotlin }
                .toSet()
        }.also { check(SøknadPdfInnhold::class in it) { "Skanningen av $MALPAKKE fant ikke malene" } }

    private companion object {
        const val ANTALL_TILFELDIGE = 200
        const val MALPAKKE = "dokument.domain.generer"
    }
}
