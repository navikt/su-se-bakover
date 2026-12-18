package no.nav.su.se.bakover.service.brev.maltest.funksjon

import dokument.domain.generer.bygger.fraOgTilDato
import dokument.domain.generer.bygger.maler.brev.BeregningFeilutbetaltBeløp
import dokument.domain.generer.bygger.maler.brev.KravgrunnlagBrev
import dokument.domain.generer.bygger.maler.brev.TilbakekrevingForhåndsvarselPdfInnhold
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.service.brev.maltest.SAKSBEHANDLER
import no.nav.su.se.bakover.service.brev.maltest.avsnitt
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

/** Funksjonstest av forhåndsvarselet om tilbakekreving: mottaker, beløp og vedlegg. */
internal class ForhåndsvarselTilbakekrevingMalTest {

    private val januar = BeregningFeilutbetaltBeløp(
        periode = Periode.create(
            LocalDate.of(2021, 1, 1),
            LocalDate.of(2021, 1, 31),
        ),
        bruttoSkalTilbakekreve = 10_000,
    )
    private val februar = BeregningFeilutbetaltBeløp(
        periode = Periode.create(
            LocalDate.of(2021, 2, 1),
            LocalDate.of(2021, 2, 28),
        ),
        bruttoSkalTilbakekreve = 2_345,
    )
    private val kravgrunnlag = KravgrunnlagBrev(
        sumBruttoSkalTilbakekreve = 12_345,
        beregningFeilutbetaltBeløp = listOf(januar, februar),
        periode = null,
    )
    private val sum = "12 345"
    private val beregningsvedlegg = "Vedlegg: Beregning av feilutbetalt beløp"

    private fun innhold(dødsbo: Boolean, kravgrunnlag: KravgrunnlagBrev?) = TilbakekrevingForhåndsvarselPdfInnhold(
        personalia = testpersonalia,
        saksbehandlerNavn = SAKSBEHANDLER,
        fritekst = "Dette har skjedd.",
        kravgrunnlag = kravgrunnlag,
        dødsbo = dødsbo,
        sakstype = Sakstype.UFØRE,
    )

    @Test
    fun `bruker får beløpet, beregningen per periode og veiledning til bruker`() {
        val bestilling = bestillingFor(innhold(dødsbo = false, kravgrunnlag = kravgrunnlag))

        bestilling.tittel() shouldBe "Varsel om at Nav vurderer å kreve tilbake feilutbetalt supplerende stønad"
        bestilling.avsnittMed("Beløpet er") shouldContain sum
        bestilling.vedleggstitler() shouldContainExactly listOf(beregningsvedlegg)
        bestilling.tabellrader() shouldContainExactly listOf(
            listOf(januar.periode.fraOgTilDato(), "10 000 kr"),
            listOf(februar.periode.fraOgTilDato(), "2 345 kr"),
        )
        bestilling.tekst() shouldContain "Slik kan du uttale deg"
        bestilling.tekst() shouldNotContain "Boet"
        bestilling.signerende() shouldContainExactly listOf(SAKSBEHANDLER)
    }

    @Test
    fun `dødsbo får beløpet knyttet til avdøde og veiledning til boet`() {
        val bestilling = bestillingFor(innhold(dødsbo = true, kravgrunnlag = kravgrunnlag))

        bestilling.tittel() shouldBe "Vi vurderer om boet må betale tilbake supplerende stønad"
        val beløp = bestilling.avsnittMed("har fått utbetalt")
        beløp shouldContain "Avdøde ${testpersonalia.fornavn} ${testpersonalia.etternavn}"
        beløp shouldContain sum
        bestilling.vedleggstitler() shouldContainExactly listOf(beregningsvedlegg)
        bestilling.tekst() shouldContain "Slik kan boet komme med en uttalelse"
        bestilling.tekst() shouldNotContain "Slik kan du uttale deg"
    }

    @Test
    fun `uten kravgrunnlag får bruker verken beløp eller beregningsvedlegg`() {
        val bestilling = bestillingFor(innhold(dødsbo = false, kravgrunnlag = null))

        bestilling.avsnitt().filter { it.contains("Beløpet er") }.shouldBeEmpty()
        bestilling.vedleggstitler().shouldBeEmpty()
    }
}
