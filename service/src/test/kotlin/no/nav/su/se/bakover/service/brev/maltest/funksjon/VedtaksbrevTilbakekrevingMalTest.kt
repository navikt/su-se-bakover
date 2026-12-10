package no.nav.su.se.bakover.service.brev.maltest.funksjon

import dokument.domain.generer.bygger.PdfBestilling
import dokument.domain.generer.bygger.ddMMyyyyFraOgTil
import dokument.domain.generer.bygger.maler.EnkeltMånedsoversikt
import dokument.domain.generer.bygger.maler.MånedsoversiktMedSum
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.Vurdering
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.service.brev.maltest.ATTESTANT
import no.nav.su.se.bakover.service.brev.maltest.SAKSBEHANDLER
import no.nav.su.se.bakover.service.brev.maltest.avsnittMed
import no.nav.su.se.bakover.service.brev.maltest.bestillingFor
import no.nav.su.se.bakover.service.brev.maltest.signerende
import no.nav.su.se.bakover.service.brev.maltest.tabellrader
import no.nav.su.se.bakover.service.brev.maltest.tekst
import no.nav.su.se.bakover.service.brev.maltest.testpersonalia
import no.nav.su.se.bakover.service.brev.maltest.tittel
import no.nav.su.se.bakover.service.brev.maltest.vedleggstitler
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Funksjonstest av vedtaksbrevet om tilbakekreving: utfallet i tittelen, vedleggene og at beløpene står i riktig
 * sammenheng. Brutto og netto har forskjellige verdier, slik at en ombytting blir synlig.
 */
internal class VedtaksbrevTilbakekrevingMalTest {

    private val januar = EnkeltMånedsoversikt(
        periode = Periode.create(
            LocalDate.of(2021, 1, 1),
            LocalDate.of(2021, 1, 31),
        ),
        vurdering = Vurdering.SkalTilbakekreve,
        bruttoSkalTilbakekreve = 10_000,
        nettoSkalTilbakekreve = 7_000,
    )
    private val februar = EnkeltMånedsoversikt(
        periode = Periode.create(
            LocalDate.of(2021, 2, 1),
            LocalDate.of(2021, 2, 28),
        ),
        vurdering = Vurdering.SkalTilbakekreve,
        bruttoSkalTilbakekreve = 2_345,
        nettoSkalTilbakekreve = 1_765,
    )
    private val månedsoversikt = MånedsoversiktMedSum(
        sorterteMåneder = listOf(januar, februar),
        sumBruttoSkalTilbakekreve = 12_345,
        sumNettoSkalTilbakekreve = 8_765,
    )
    private val brutto = "12 345"
    private val netto = "8 765"
    private val ikkeTilbakekrevdBrutto = "4 321"
    private val summeringsrad = listOf("sum", "", "", "$brutto kroner", "$netto kroner")

    private val klagevedlegg = "Vedlegg: Informasjon om klage og anke"
    private val oversiktsvedlegg = "Vedlegg: Oversikt over feilutbetalingen"
    private val brukersInnsyn = "Du har rett til innsyn"

    private fun innhold(skalTilbakekreve: Boolean, dødsbo: Boolean) = VedtaksbrevTilbakekrevingsbehandlingPdfInnhold(
        sakstype = Sakstype.UFØRE,
        personalia = testpersonalia,
        saksbehandlerNavn = SAKSBEHANDLER,
        attestantNavn = ATTESTANT,
        fritekst = "Begrunnelse for vedtaket.",
        månedsoversiktMedSum = månedsoversikt,
        skalTilbakekreve = skalTilbakekreve,
        dødsbo = dødsbo,
        bruttoSkalIkkeTilbakekreveSummert = 4_321,
    )

    /** Radene i tabellen i oversiktsvedlegget, som har fem kolonner. */
    private fun PdfBestilling.oversiktsrader(): List<List<String>> = tabellrader().filter { it.size == summeringsrad.size }

    @Test
    fun `bruker som skal betale tilbake får utfall, beløp og begge vedlegg`() {
        val bestilling = bestillingFor(innhold(skalTilbakekreve = true, dødsbo = false))

        bestilling.tittel() shouldBe "Du må betale tilbake supplerende stønad"
        bestilling.vedleggstitler() shouldContainExactly listOf(klagevedlegg, oversiktsvedlegg)

        val førSkatt = bestilling.avsnittMed("Beløpet du skylder før skatt")
        førSkatt shouldContain brutto
        førSkatt shouldNotContain netto
        val etterSkatt = bestilling.avsnittMed("Du skal betale")
        etterSkatt shouldContain netto
        etterSkatt shouldNotContain brutto

        val oversikt = bestilling.oversiktsrader()
        oversikt.map { it.first() } shouldContainExactly listOf(januar.periode.ddMMyyyyFraOgTil(), februar.periode.ddMMyyyyFraOgTil(), "sum")
        oversikt.last() shouldBe summeringsrad

        bestilling.tekst() shouldContain brukersInnsyn
        bestilling.tekst() shouldNotContain "Boet"
        bestilling.signerende() shouldContainExactly listOf(SAKSBEHANDLER, ATTESTANT)
    }

    @Test
    fun `bruker som ikke skal betale tilbake får utfall og beløp, uten vedlegg`() {
        val bestilling = bestillingFor(innhold(skalTilbakekreve = false, dødsbo = false))

        bestilling.tittel() shouldBe "Du må ikke betale tilbake supplerende stønad"
        bestilling.vedleggstitler().shouldBeEmpty()
        bestilling.avsnittMed("ikke skal betale tilbake for mye utbetalt") shouldContain ikkeTilbakekrevdBrutto
        bestilling.tekst() shouldNotContain brutto
        bestilling.tekst() shouldNotContain netto
        bestilling.tekst() shouldContain brukersInnsyn
        bestilling.tekst() shouldNotContain "Boet"
        bestilling.signerende() shouldContainExactly listOf(SAKSBEHANDLER, ATTESTANT)
    }

    @Test
    fun `dødsbo som skal betale tilbake får utfall, beløp og oversikten, men ikke klagevedlegget til bruker`() {
        val bestilling = bestillingFor(innhold(skalTilbakekreve = true, dødsbo = true))

        bestilling.tittel() shouldBe "Boet må betale tilbake supplerende stønad"
        bestilling.vedleggstitler() shouldContainExactly listOf(oversiktsvedlegg)

        val beløp = bestilling.avsnittMed("Beløpet boet skylder før skatt")
        beløp.indexOf(brutto) shouldBeGreaterThan -1
        beløp.indexOf(brutto) shouldBeLessThan beløp.indexOf(netto)
        bestilling.oversiktsrader().last() shouldBe summeringsrad

        bestilling.tekst() shouldContain "Boet har rett til innsyn"
        bestilling.tekst() shouldNotContain brukersInnsyn
    }
}
