package no.nav.su.se.bakover.service.brev.migrerTilPdfBygger

import arrow.core.getOrElse
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.dokument.infrastructure.client.PdfByggerKlientImpl
import no.nav.su.se.bakover.service.brev.PdfByggerExtension
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.avsluttRevurderingPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.avsluttRevurderingVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.avvistSøknadVedtakPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.avvistSøknadVedtakVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.forhåndsvarselPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.forventetForhåndsvarselVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.fritekstDokumentPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.fritekstDokumentVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.innkallingKontrollsamtalePdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.innkallingKontrollsamtaleVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.kontrollnotatPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.kontrollnotatVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.opphørsvedtakPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.opphørsvedtakVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.påminnelseOmNyStønadsperiodePdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.påminnelseOmNyStønadsperiodeVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.revurderingAvInntektPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.revurderingAvInntektVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.skattegrunnlagPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.skattegrunnlagVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.søknadTrukketPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.søknadTrukketVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.vedtakAvslagPdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.vedtakAvslagVerdier
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.vedtakInnvilgelsePdf
import no.nav.su.se.bakover.service.brev.migrerTilPdfBygger.testdata.vedtakInnvilgelseVerdier
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.extension.ExtendWith
import java.nio.file.Files
import java.nio.file.Path

val testDataTypet: Map<PdfInnhold, List<String>> = mapOf(
    forhåndsvarselPdf to forventetForhåndsvarselVerdier,
    innkallingKontrollsamtalePdf to innkallingKontrollsamtaleVerdier,
    kontrollnotatPdf to kontrollnotatVerdier,
    vedtakInnvilgelsePdf to vedtakInnvilgelseVerdier,
    fritekstDokumentPdf to fritekstDokumentVerdier,
    vedtakAvslagPdf to vedtakAvslagVerdier,
    skattegrunnlagPdf to skattegrunnlagVerdier,
    søknadTrukketPdf to søknadTrukketVerdier,
    avvistSøknadVedtakPdf to avvistSøknadVedtakVerdier,
    påminnelseOmNyStønadsperiodePdf to påminnelseOmNyStønadsperiodeVerdier,
    opphørsvedtakPdf to opphørsvedtakVerdier,
    revurderingAvInntektPdf to revurderingAvInntektVerdier,
    avsluttRevurderingPdf to avsluttRevurderingVerdier,
)

@Tag("pdf-integrasjon")
@ExtendWith(PdfByggerExtension::class)
class PdfByggerMigreringTest(private val klient: PdfByggerKlientImpl) {
    private val utdata = Path.of("build/pdf-integrasjon").also { Files.createDirectories(it) }

    @TestFactory
    fun `pdf fra pdf-bygger inneholder samme tekst som pdf fra pdfgen typet data`() =
        testDataTypet.map { (pdfInnhold, forventetInnholdVerdier) ->
            val navn = pdfInnhold.javaClass.simpleName
            DynamicTest.dynamicTest(navn) {
                val bestilling = pdfInnhold.lagPdfBestilling()
                sammenlignGammelOgNyPdf(navn, bestilling, forventetInnholdVerdier)
            }
        }

    private fun sammenlignGammelOgNyPdf(
        navn: String,
        bestilling: PdfBestilling,
        forventet: List<String>,
    ) {
        val nyPdf = klient.lagPdf(bestilling).getOrElse { throw IllegalStateException("PdfBygger feilet") }.getContent()
        Files.write(utdata.resolve("$navn.pdf"), nyPdf)
        val nyResultat = sammenlignOrd(forventet, PdfTekst.ord(nyPdf))

        val tillatt = Ramme.tillatteOrd(bestilling)
        val uventetNy = nyResultat.ekstra.filterNot { it in tillatt }

        val feil = buildList {
            if (nyResultat.mangler.isNotEmpty()) add("ny PDF mangler: ${nyResultat.mangler}")
            if (uventetNy.isNotEmpty()) add("ny PDF har uventet tekst: $uventetNy")
        }
        if (feil.isNotEmpty()) throw AssertionError("$navn:\n" + feil.joinToString("\n"))
    }
}
