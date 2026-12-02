package no.nav.su.se.bakover.service.brev

import arrow.core.left
import arrow.core.right
import dokument.domain.KunneIkkeGenererePdf
import dokument.domain.PdfGenerator
import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.generer.DokumentMal
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.forhåndsvarsel
import dokument.domain.generer.bygger.maler.fritekstDokument
import dokument.domain.generer.bygger.maler.innkallingKontrollsamtale
import dokument.domain.generer.bygger.maler.kontrollnotat
import dokument.domain.generer.bygger.maler.revurderingAvInntekt
import dokument.domain.generer.bygger.maler.soknad
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.domain.søknad.lagSøknadPdfInnhold
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.forhåndsvarselPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.fritekstDokumentPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.innkallingKontrollsamtalePdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.kontrollnotatPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.revurderingAvInntektPdf
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.søknad.søknadinnholdUføre
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import person.domain.Person
import java.io.ByteArrayOutputStream
import java.util.UUID

internal class PdfByggerServiceTest {

    @Test
    fun `velger riktig malbygger for støttede innholdsmodeller`() {
        val forventninger = listOf(
            kontrollnotatPdf to kontrollnotat(kontrollnotatPdf.dokumentMal.tittel, kontrollnotatPdf),
            forhåndsvarselPdf to forhåndsvarsel(forhåndsvarselPdf.dokumentMal.tittel, forhåndsvarselPdf),
            innkallingKontrollsamtalePdf to innkallingKontrollsamtale(
                innkallingKontrollsamtalePdf.dokumentMal.tittel,
                innkallingKontrollsamtalePdf,
            ),
            fritekstDokumentPdf to fritekstDokument(fritekstDokumentPdf.dokumentMal.tittel, fritekstDokumentPdf),
            revurderingAvInntektPdf to revurderingAvInntekt(
                revurderingAvInntektPdf.dokumentMal.tittel,
                revurderingAvInntektPdf,
            ),
        )
        val pdf = PdfA(lagPdf(antallSider = 1))
        val klient = mock<PensjonPdfByggerKlient> {
            on { lagPdf(any()) } doReturn pdf.right()
        }
        val gammelKlient = mock<PdfGenerator>()
        val service = PdfByggerService(klient)

        forventninger.forEach { (innhold, forventetBestilling) ->
            service.genererPdf(innhold) shouldBe pdf.right()
            verify(klient).lagPdf(forventetBestilling)
        }
        verifyNoInteractions(gammelKlient)
    }

    @Test
    fun `velger søknadsbygger for konkret søknadsinnhold`() {
        val innhold = lagSøknadPdfInnhold(
            saksnummer = Saksnummer(2021),
            sakstype = Sakstype.UFØRE,
            søknadsId = UUID.randomUUID(),
            navn = Person.Navn("Test", null, "Testesen"),
            søknadOpprettet = fixedTidspunkt,
            søknadInnhold = søknadinnholdUføre(),
            clock = fixedClock,
        )
        val pdf = PdfA(lagPdf(antallSider = 1))
        val klient = mock<PensjonPdfByggerKlient> {
            on { lagPdf(any()) } doReturn pdf.right()
        }
        val gammelKlient = mock<PdfGenerator>()
        val service = PdfByggerService(klient)

        service.genererPdf(innhold) shouldBe pdf.right()

        verify(klient).lagPdf(soknad(innhold))
        verifyNoInteractions(gammelKlient)
    }

    @Test
    fun `aktivert mal med ukjent innholdstype returnerer Left`() {
        val klient = mock<PensjonPdfByggerKlient>()
        val gammelKlient = mock<PdfGenerator>()
        val service = PdfByggerService(klient)

        listOf(DokumentMal.Lokalkontor.Kontrollnotat, DokumentMal.Lokalkontor.Søknad).forEach { mal ->
            val innhold = object : PdfInnhold {
                override val dokumentMal = mal
                override val sakstype = Sakstype.UFØRE
            }
            service.genererPdf(innhold) shouldBe KunneIkkeGenererePdf.left()
        }

        verifyNoInteractions(klient, gammelKlient)
    }

    private fun lagPdf(antallSider: Int): ByteArray = PDDocument().use { dokument ->
        repeat(antallSider) { dokument.addPage(PDPage()) }
        ByteArrayOutputStream().use { output ->
            dokument.save(output)
            output.toByteArray()
        }
    }
}
