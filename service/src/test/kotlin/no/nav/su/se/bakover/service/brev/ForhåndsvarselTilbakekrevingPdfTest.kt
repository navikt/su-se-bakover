package no.nav.su.se.bakover.service.brev

import arrow.core.getOrElse
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.kroner
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.PdfTekst
import no.nav.su.se.bakover.test.kravgrunnlag.kravgrunnlag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import tilbakekreving.domain.forhåndsvarsel.ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand
import java.util.UUID

@ExtendWith(PdfByggerExtension::class)
internal class ForhåndsvarselTilbakekrevingPdfTest(private val klient: PdfByggerKlientImpl) {

    private val personalia = PersonaliaPdfInnhold(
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
        val pdfTekst = lagPdfTekst(command)
        verifiserAtDataErBruktIPdf(command, pdfTekst)

        pdfTekst.filterNot { it.isWhitespace() } shouldContain
            "Varsel om at Nav vurderer å kreve tilbake feilutbetalt supplerende stønad".filterNot { it.isWhitespace() }
        val sumBruttoSkalTilbakekreve = requireNotNull(command.kravgrunnlag).summertBruttoFeilutbetaling.kroner(utenDesimaler = true)
        pdfTekst shouldContain "Beløpet er ${normalisert(sumBruttoSkalTilbakekreve)} kroner før skatt."
        pdfTekst shouldContain "Slik kan du uttale deg"
        pdfTekst shouldNotContain "Boet"
    }

    @Test
    fun `skal generere pdf for forhåndsvarsel tilbakekreving rettet mot dødsbo`() {
        val dødsboCommand = command.copy(dødsbo = true)
        val pdfTekst = lagPdfTekst(dødsboCommand)
        verifiserAtDataErBruktIPdf(dødsboCommand, pdfTekst)

        pdfTekst shouldContain "Vi vurderer om boet må betale tilbake supplerende stønad"
        pdfTekst shouldContain normalisert(
            "Avdøde ${personalia.fornavn} ${personalia.etternavn} har fått utbetalt " +
                "${requireNotNull(dødsboCommand.kravgrunnlag).summertBruttoFeilutbetaling.kroner(utenDesimaler = true)} kroner for mye",
        )
        pdfTekst shouldContain "Slik kan boet komme med en uttalelse"
        pdfTekst shouldNotContain "Slik kan du uttale deg"
    }

    @Test
    fun `skal generere pdf for forhåndsvarsel tilbakekreving til bruker uten kravgrunnlag`() {
        val utenKravgrunnlag = command.copy(kravgrunnlag = null)
        val pdfTekst = lagPdfTekst(utenKravgrunnlag)
        pdfTekst shouldContain requireNotNull(utenKravgrunnlag.fritekst)
        pdfTekst shouldContain SAKSBEHANDLER
        pdfTekst shouldNotContain "Beløpet er"
        pdfTekst shouldNotContain "Vedlegg: Beregning av feilutbetalt beløp"
    }

    private fun verifiserAtDataErBruktIPdf(command: ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand, pdfTekst: String) {
        val kravgrunnlag = requireNotNull(command.kravgrunnlag)
        pdfTekst shouldContain normalisert(kravgrunnlag.summertBruttoFeilutbetaling.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(requireNotNull(command.fritekst))
        pdfTekst shouldContain "Vedlegg: Beregning av feilutbetalt beløp"
        kravgrunnlag.grunnlagsperioder.forEach {
            pdfTekst shouldContain it.periode.ddMMyyyy()
            pdfTekst shouldContain normalisert(it.bruttoFeilutbetaling.kroner(utenDesimaler = true))
        }

        pdfTekst shouldContain SAKSBEHANDLER
        pdfTekst shouldContain personalia.fornavn
        pdfTekst shouldContain personalia.etternavn
        pdfTekst shouldContain StringBuilder(personalia.fødselsnummer).insert(6, " ").toString()
        pdfTekst shouldContain personalia.saksnummer.toString()
    }

    private fun lagPdfTekst(command: ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand): String {
        val bestilling = command.lagInnholdOgPdfBestilling(
            personalia = personalia,
            saksbehandler = SAKSBEHANDLER,
        ).pdfBestilling
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        return PdfTekst.tekst(nyPdf)
    }

    private fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")

    private companion object {
        const val SAKSBEHANDLER = "Malenia, blade of Miquella"
    }
}
