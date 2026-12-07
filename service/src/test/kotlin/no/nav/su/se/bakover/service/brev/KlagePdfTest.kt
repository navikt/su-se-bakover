import arrow.core.getOrElse
import dokument.domain.generer.PersonaliaPdfInnhold
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.domain.brev.command.KlageDokumentCommand
import no.nav.su.se.bakover.service.brev.PdfByggerExtension
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.PdfTekst
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.LocalDate

@ExtendWith(PdfByggerExtension::class)
internal class KlagePdfTest(private val klient: PdfByggerKlientImpl) {

    private val personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    )
    private val sendtTilKlageinstansCommand =
        KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
            fødselsnummer = Fnr("12345678901"),
            saksnummer = Saksnummer(2021L),
            sakstype = Sakstype.ALDER,
            saksbehandler = NavIdentBruker.Saksbehandler("Malenia, blade of Miquella"),
            attestant = null,
            fritekst = "Her kommer det en lang fritekst om hvorfor saken din er sendt til klageinstansen.",
            klageDato = LocalDate.of(2021, 12, 20),
            vedtaksbrevDato = LocalDate.of(2021, 12, 1),
            dødsbo = false,
        )

    private val avvistKlageCommand = KlageDokumentCommand.Avvist(
        fødselsnummer = Fnr("12345678901"),
        saksnummer = Saksnummer(2021L),
        sakstype = Sakstype.ALDER,
        saksbehandler = NavIdentBruker.Saksbehandler("Malenia, blade of Miquella"),
        attestant = null,
        fritekst = "Her kommer det en lang fritekst om hvorfor klagen din er avvist.",
        dødsbo = false,
    )

    @Test
    fun `skal generere riktig pdf for oversendelse av klage med dødsbo`() {
        val pdfTekst = genererOgVerifiserKlagePdf(dødsbo = true)

        pdfTekst shouldContain "Boet har rett til innsyn"
        pdfTekst shouldNotContain "Du har rett til innsyn"
    }

    @Test
    fun `skal generere riktig pdf for oversendelse av klage uten dødsbo`() {
        val pdfTekst = genererOgVerifiserKlagePdf(dødsbo = false)

        pdfTekst shouldContain "Du har rett til innsyn"
        pdfTekst shouldNotContain "Boet har rett til innsyn"
    }

    @Test
    fun `skal generere riktig pdf for avvist klage med dødsbo`() {
        val pdfTekst = genererOgVerifiserAvvistKlagePdf(dødsbo = true)

        pdfTekst shouldContain "Nav har avvist dødsboets klage"
        pdfTekst shouldNotContain "Nav har avvist klagen din"
    }

    @Test
    fun `skal generere riktig pdf for avvist klage uten dødsbo`() {
        val pdfTekst = genererOgVerifiserAvvistKlagePdf(dødsbo = false)

        pdfTekst shouldContain "Nav har avvist klagen din"
        pdfTekst shouldNotContain "Nav har avvist dødsboets klage"
    }

    private fun genererOgVerifiserKlagePdf(dødsbo: Boolean): String {
        val command = sendtTilKlageinstansCommand.copy(dødsbo = dødsbo)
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
        pdfTekst shouldContain normalisert(command.fritekst)
        pdfTekst shouldContain normalisert(command.klageDato.ddMMyyyy())
        pdfTekst shouldContain normalisert(SAKSBEHANDLER)
        pdfTekst shouldContain normalisert(ATTESTANT)
        pdfTekst shouldContain normalisert(personalia.fornavn)
        pdfTekst shouldContain normalisert(personalia.etternavn)
        pdfTekst shouldContain normalisert(personalia.fødselsnummer)
        pdfTekst shouldContain normalisert(personalia.saksnummer.toString())

        return pdfTekst
    }

    private fun genererOgVerifiserAvvistKlagePdf(dødsbo: Boolean): String {
        val command = avvistKlageCommand.copy(dødsbo = dødsbo)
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
        pdfTekst shouldContain normalisert(command.fritekst)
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
