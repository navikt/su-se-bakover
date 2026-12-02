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
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.vurderingerMedKrav
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import tilbakekreving.domain.vedtaksbrev.VedtaksbrevTilbakekrevingsbehandlingDokumentCommand
import tilbakekreving.domain.vedtaksbrev.fromBrevCommand
import tilbakekreving.domain.vurdering.Vurdering
import tilbakekreving.domain.vurdering.Vurderinger
import java.util.UUID

@ExtendWith(PdfByggerExtension::class)
internal class VedtaksbrevTilbakekrevingPdfTest(private val klient: PdfByggerKlientImpl) {

    private val personalia = PersonaliaPdfInnhold(
        dato = "01.01.2020",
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
        val pdfInnhold = skalTilbakekreveCommand
            .copy(dødsbo = dødsbo)
            .fromBrevCommand(
                personalia = personalia,
                saksbehandlerNavn = "Malenia, blade of Miquella",
                attestantNavn = "James Eugene Raynor",
                clock = fixedClock,
            )
        val bestilling = requireNotNull(pdfInnhold.tilPdfBestilling())
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        val pdfTekst = PdfTekst.ord(nyPdf).joinToString(" ") { it.ord }

        fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")
        pdfTekst shouldContain normalisert(requireNotNull(pdfInnhold.fritekst))
        pdfTekst shouldContain normalisert(pdfInnhold.månedsoversiktMedSum.sumBruttoSkalTilbakekreve.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(pdfInnhold.månedsoversiktMedSum.sumNettoSkalTilbakekreve.kroner(utenDesimaler = true))
        pdfInnhold.månedsoversiktMedSum.sorterteMåneder.forEach {
            pdfTekst shouldContain normalisert(it.periode)
        }
        pdfTekst shouldContain "Vedlegg Oversikt over feilutbetalingen"
        pdfTekst shouldContain normalisert(pdfInnhold.saksbehandlerNavn)
        pdfTekst shouldContain normalisert(requireNotNull(pdfInnhold.attestantNavn))
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.fornavn)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.etternavn)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.fødselsnummer)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.saksnummer.toString())

        return pdfTekst
    }

    private fun genererOgVerifiserSkalIkkeTilbakekrevePdf(dødsbo: Boolean): String {
        val pdfInnhold = skalIkkeTilbakekreveCommand
            .copy(dødsbo = dødsbo)
            .fromBrevCommand(
                personalia = personalia,
                saksbehandlerNavn = "Malenia, blade of Miquella",
                attestantNavn = "James Eugene Raynor",
                clock = fixedClock,
            )
        val bestilling = requireNotNull(pdfInnhold.tilPdfBestilling())
        val nyPdf = klient.lagPdf(bestilling).getOrElse {
            throw IllegalStateException("PdfBygger feilet")
        }.getContent()
        val pdfTekst = PdfTekst.ord(nyPdf).joinToString(" ") { it.ord }

        fun normalisert(verdi: String) = PdfTekst.innholdsord(verdi).joinToString(" ")
        pdfTekst shouldContain normalisert(requireNotNull(pdfInnhold.fritekst))
        pdfTekst shouldContain normalisert(pdfInnhold.bruttoSkalIkkeTilbakekreveSummert.kroner(utenDesimaler = true))
        pdfTekst shouldContain normalisert(pdfInnhold.saksbehandlerNavn)
        pdfTekst shouldContain normalisert(requireNotNull(pdfInnhold.attestantNavn))
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.fornavn)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.etternavn)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.fødselsnummer)
        pdfTekst shouldContain normalisert(pdfInnhold.personalia.saksnummer.toString())

        return pdfTekst
    }
}
