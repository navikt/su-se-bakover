package no.nav.su.se.bakover.service.brev

import arrow.core.getOrElse
import arrow.core.nonEmptyListOf
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.kroner
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.januar
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.PdfTekst
import no.nav.su.se.bakover.test.vurderingerMedKrav
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import tilbakekreving.domain.vedtaksbrev.VedtaksbrevTilbakekrevingsbehandlingDokumentCommand
import tilbakekreving.domain.vedtaksbrev.månedsoversiktMedSum
import tilbakekreving.domain.vurdering.Vurdering
import tilbakekreving.domain.vurdering.Vurderinger
import java.util.UUID

@ExtendWith(PdfByggerExtension::class)
internal class VedtaksbrevTilbakekrevingPdfTest(private val klient: PdfByggerKlientImpl) {

    private val personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    )

    private val skalTilbakekreveCommand = VedtaksbrevTilbakekrevingsbehandlingDokumentCommand(
        fødselsnummer = Fnr("12345678901"),
        saksnummer = Saksnummer(2021L),
        correlationId = CorrelationId.generate(),
        sakId = UUID.randomUUID(),
        sakstype = Sakstype.UFØRE,
        saksbehandler = NavIdentBruker.Saksbehandler("Malenia, blade of Miquella"),
        attestant = NavIdentBruker.Attestant("James Eugene Raynor"),
        fritekst = "Her kommer det en lang fritekst om hvorfor du må betale tilbake.",
        vurderingerMedKrav = vurderingerMedKrav(
            perioderVurderinger = nonEmptyListOf(
                Vurderinger.Periodevurdering(
                    periode = januar(2021),
                    vurdering = Vurdering.SkalTilbakekreve,
                ),
            ),
        ),
        skalTilbakekreve = true,
        dødsbo = false,
    )

    private val skalIkkeTilbakekreveCommand = VedtaksbrevTilbakekrevingsbehandlingDokumentCommand(
        fødselsnummer = Fnr("12345678901"),
        saksnummer = Saksnummer(2021L),
        correlationId = CorrelationId.generate(),
        sakId = UUID.randomUUID(),
        sakstype = Sakstype.UFØRE,
        saksbehandler = NavIdentBruker.Saksbehandler("Malenia, blade of Miquella"),
        attestant = NavIdentBruker.Attestant("James Eugene Raynor"),
        fritekst = "Her kommer det en lang fritekst om hvorfor du ikke må betale tilbake.",
        vurderingerMedKrav = vurderingerMedKrav(
            perioderVurderinger = nonEmptyListOf(
                Vurderinger.Periodevurdering(
                    periode = januar(2021),
                    vurdering = Vurdering.SkalIkkeTilbakekreve,
                ),
            ),
        ),
        skalTilbakekreve = false,
        dødsbo = false,
    )

    @Test
    fun `skal generere riktig pdf for vedtaksbrev tilbakekreving når bruker skal betale tilbake`() {
        val pdfTekst = genererOgVerifiserSkalTilbakekrevePdf(dødsbo = false)

        pdfTekst shouldContain "Du må betale tilbake supplerende stønad"
        pdfTekst shouldContain "Du har rett til innsyn"
        pdfTekst shouldContain "Vedlegg Informasjon om klage og anke"
        pdfTekst shouldNotContain "Boet"
    }

    @Test
    fun `skal generere riktig pdf for vedtaksbrev tilbakekreving med dødsbo`() {
        val pdfTekst = genererOgVerifiserSkalTilbakekrevePdf(dødsbo = true)

        pdfTekst shouldContain "Boet må betale tilbake supplerende stønad"
        pdfTekst shouldContain "Boet har rett til innsyn"
        pdfTekst shouldNotContain "Du har rett til innsyn"
        pdfTekst shouldNotContain "Vedlegg Informasjon om klage og anke"
    }

    @Test
    fun `skal generere riktig pdf for vedtaksbrev tilbakekreving når bruker ikke skal betale tilbake`() {
        val pdfTekst = genererOgVerifiserSkalIkkeTilbakekrevePdf(dødsbo = false)

        pdfTekst shouldContain "Du må ikke betale tilbake supplerende stønad"
        pdfTekst shouldContain "Du har rett til innsyn"
        pdfTekst shouldNotContain "Vedlegg Informasjon om klage og anke"
        pdfTekst shouldNotContain "Vedlegg Oversikt over feilutbetalingen"
        pdfTekst shouldNotContain "Boet"
    }

    private fun genererOgVerifiserSkalTilbakekrevePdf(dødsbo: Boolean): String {
        val command = skalTilbakekreveCommand.copy(dødsbo = dødsbo)
        val bestilling = command
            .lagInnholdOgPdfBestilling(
                personalia = personalia,
                saksbehandler = SAKSBEHANDLER,
                attestant = ATTESTANT,
            ).pdfBestilling
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        val pdfTekst = PdfTekst.ord(nyPdf).joinToString(" ") { it.ord }

        fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")
        val månedsoversiktMedSum = command.vurderingerMedKrav.månedsoversiktMedSum()
        pdfTekst shouldContain normalisert(requireNotNull(command.fritekst))
        pdfTekst shouldContain normalisert(månedsoversiktMedSum.sumBruttoSkalTilbakekreve.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(månedsoversiktMedSum.sumNettoSkalTilbakekreve.kroner(utenDesimaler = true))
        månedsoversiktMedSum.sorterteMåneder.forEach {
            pdfTekst shouldContain normalisert(it.periode)
        }
        pdfTekst shouldContain "Vedlegg Oversikt over feilutbetalingen"
        pdfTekst shouldContain normalisert(SAKSBEHANDLER)
        pdfTekst shouldContain normalisert(ATTESTANT)
        pdfTekst shouldContain normalisert(personalia.fornavn)
        pdfTekst shouldContain normalisert(personalia.etternavn)
        pdfTekst shouldContain normalisert(personalia.fødselsnummer)
        pdfTekst shouldContain normalisert(personalia.saksnummer.toString())

        return pdfTekst
    }

    private fun genererOgVerifiserSkalIkkeTilbakekrevePdf(dødsbo: Boolean): String {
        val command = skalIkkeTilbakekreveCommand.copy(dødsbo = dødsbo)
        val bestilling = command
            .lagInnholdOgPdfBestilling(
                personalia = personalia,
                saksbehandler = SAKSBEHANDLER,
                attestant = ATTESTANT,
            ).pdfBestilling
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        val pdfTekst = PdfTekst.ord(nyPdf).joinToString(" ") { it.ord }

        fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")
        pdfTekst shouldContain normalisert(requireNotNull(command.fritekst))
        pdfTekst shouldContain normalisert(command.vurderingerMedKrav.bruttoSkalIkkeTilbakekreveSummert.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(SAKSBEHANDLER)
        pdfTekst shouldContain normalisert(ATTESTANT)
        pdfTekst shouldContain normalisert(personalia.fornavn)
        pdfTekst shouldContain normalisert(personalia.etternavn)
        pdfTekst shouldContain normalisert(personalia.fødselsnummer)
        pdfTekst shouldContain normalisert(personalia.saksnummer.toString())

        return pdfTekst
    }

    private companion object {
        const val SAKSBEHANDLER = "Malenia, blade of Miquella"
        const val ATTESTANT = "James Eugene Raynor"
    }
}
