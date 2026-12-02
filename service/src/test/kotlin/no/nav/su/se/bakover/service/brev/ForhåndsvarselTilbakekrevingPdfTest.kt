package no.nav.su.se.bakover.service.brev

import arrow.core.getOrElse
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.kroner
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.PdfTekst
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.kravgrunnlag.kravgrunnlag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import tilbakekreving.domain.forhåndsvarsel.ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand
import tilbakekreving.domain.forhåndsvarsel.fromBrevCommand
import java.util.UUID

@ExtendWith(PdfByggerExtension::class)
internal class ForhåndsvarselTilbakekrevingPdfTest(private val klient: PdfByggerKlientImpl) {

    private val personalia = PersonaliaPdfInnhold(
        dato = "01.01.2020",
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    )

    private val command = ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand(
        fødselsnummer = Fnr("12345678901"),
        saksnummer = Saksnummer(2021L),
        correlationId = CorrelationId.generate(),
        sakId = UUID.randomUUID(),
        sakstype = Sakstype.UFØRE,
        saksbehandler = NavIdentBruker.Saksbehandler("Malenia, blade of Miquella"),
        fritekst = "Her kommer det en lang fritekst om hva som har skjedd.",
        kravgrunnlag = kravgrunnlag(saksnummer = Saksnummer(2021L)),
        dødsbo = false,
    )

    @Test
    fun `skal generere pdf for forhåndsvarsel tilbakekreving rettet mot bruker`() {
        val pdfInnhold = command.tilPdfInnhold()
        val pdfTekst = lagPdfTekst(pdfInnhold)
        verifiserAtDataErBruktIPdf(pdfInnhold, pdfTekst)

        pdfTekst.filterNot { it.isWhitespace() } shouldContain
            "Varsel om at Nav vurderer å kreve tilbake feilutbetalt supplerende stønad".filterNot { it.isWhitespace() }
        val sumBruttoSkalTilbakekreve = requireNotNull(pdfInnhold.kravgrunnlag).sumBruttoSkalTilbakekreve.kroner(utenDesimaler = true)
        pdfTekst shouldContain "Beløpet er ${normalisert(sumBruttoSkalTilbakekreve)} kroner før skatt."
        pdfTekst shouldContain "Slik kan du uttale deg"
        pdfTekst shouldNotContain "Boet"
    }

    @Test
    fun `skal generere pdf for forhåndsvarsel tilbakekreving rettet mot dødsbo`() {
        val pdfInnhold = command.copy(
            dødsbo = true,
        ).tilPdfInnhold()
        val pdfTekst = lagPdfTekst(pdfInnhold)
        verifiserAtDataErBruktIPdf(pdfInnhold, pdfTekst)

        pdfTekst shouldContain "Vi vurderer om boet må betale tilbake supplerende stønad"
        pdfTekst shouldContain normalisert(
            "Avdøde ${pdfInnhold.personalia.fornavn} ${pdfInnhold.personalia.etternavn} har fått utbetalt " +
                "${requireNotNull(pdfInnhold.kravgrunnlag).sumBruttoSkalTilbakekreve.kroner(utenDesimaler = true)} kroner for mye",
        )
        pdfTekst shouldContain "Slik kan boet komme med en uttalelse"
        pdfTekst shouldNotContain "Slik kan du uttale deg"
    }

    @Test
    fun `skal generere pdf for forhåndsvarsel tilbakekreving til bruker uten kravgrunnlag`() {
        val pdfInnhold = command.copy(
            kravgrunnlag = null,
        ).tilPdfInnhold()
        val pdfTekst = lagPdfTekst(pdfInnhold)
        pdfTekst shouldContain requireNotNull(pdfInnhold.fritekst)
        pdfTekst shouldContain pdfInnhold.saksbehandlerNavn
        pdfTekst shouldNotContain "Beløpet er"
        pdfTekst shouldNotContain "Vedlegg: Beregning av feilutbetalt beløp"
    }

    private fun verifiserAtDataErBruktIPdf(pdfInnhold: ForhåndsvarselTilbakekrevingPdfInnhold, pdfTekst: String) {
        val kravgrunnlag = requireNotNull(pdfInnhold.kravgrunnlag)
        pdfTekst shouldContain normalisert(kravgrunnlag.sumBruttoSkalTilbakekreve.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(requireNotNull(pdfInnhold.fritekst))
        pdfTekst shouldContain "Vedlegg: Beregning av feilutbetalt beløp"
        kravgrunnlag.beregningFeilutbetaltBeløp.forEach {
            pdfTekst shouldContain it.periode
            pdfTekst shouldContain normalisert(it.bruttoSkalTilbakekreve.kroner(utenDesimaler = true))
        }

        pdfTekst shouldContain pdfInnhold.saksbehandlerNavn
        pdfTekst shouldContain pdfInnhold.personalia.fornavn
        pdfTekst shouldContain pdfInnhold.personalia.etternavn
        pdfTekst shouldContain StringBuilder(pdfInnhold.personalia.fødselsnummer).insert(6, " ").toString()
        pdfTekst shouldContain pdfInnhold.personalia.saksnummer.toString()
    }

    private fun ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand.tilPdfInnhold() =
        fromBrevCommand(
            personalia = personalia,
            saksbehandlerNavn = "Malenia, blade of Miquella",
            clock = fixedClock,
        ) as ForhåndsvarselTilbakekrevingPdfInnhold

    private fun lagPdfTekst(pdfInnhold: ForhåndsvarselTilbakekrevingPdfInnhold): String {
        val bestilling = requireNotNull(pdfInnhold.tilPdfBestilling())
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        return PdfTekst.tekst(nyPdf)
    }

    private fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")
}
