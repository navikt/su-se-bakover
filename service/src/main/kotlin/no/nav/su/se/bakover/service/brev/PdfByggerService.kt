package no.nav.su.se.bakover.service.brev

import arrow.core.Either
import arrow.core.left
import dokument.domain.KunneIkkeGenererePdf
import dokument.domain.PdfGenerator
import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import dokument.domain.generer.bygger.maler.AvslagSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.AvsluttRevurderingPdfInnhold
import dokument.domain.generer.bygger.maler.AvvistSøknadVedtakPdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselPdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.FritekstPdfInnhold
import dokument.domain.generer.bygger.maler.InnkallingTilKontrollsamtalePdfInnhold
import dokument.domain.generer.bygger.maler.InnvilgetSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.KlagePdfInnhold
import dokument.domain.generer.bygger.maler.KontrollnotatPdfInnholdNy
import dokument.domain.generer.bygger.maler.OpphørsvedtakPdfInnhold
import dokument.domain.generer.bygger.maler.PåminnelseNyStønadsperiodePdfInnhold
import dokument.domain.generer.bygger.maler.RevurderingAvInntektPdfInnhold
import dokument.domain.generer.bygger.maler.SøknadPdfInnhold
import dokument.domain.generer.bygger.maler.TrukketSøknadPdfInnhold
import dokument.domain.generer.bygger.maler.VedtakVedReguleringPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.skattegrunnlag.SkattegrunnlagsPdfInnhold
import no.nav.su.se.bakover.common.domain.PdfA
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class PdfByggerService(
    val klient: PensjonPdfByggerKlient,
    private val log: Logger = LoggerFactory.getLogger(PdfByggerService::class.java),
) : PdfGenerator {
    override fun genererPdf(pdfInnhold: PdfInnhold): Either<KunneIkkeGenererePdf, PdfA> {
        val mal = pdfInnhold.dokumentMal
        val bestilling = pdfInnhold.tilPdfBestilling()
        if (bestilling == null) {
            log.error("Aktivert PDF-mal {} mangler bygger for innholdstype {}", mal.javaClass.name, pdfInnhold.javaClass.name)
            return KunneIkkeGenererePdf.left()
        }
        return klient.lagPdf(bestilling).mapLeft {
            log.error("Kunne ikke generere PDF med pdf-bygger for mal ${mal.javaClass.name}.")
            KunneIkkeGenererePdf
        }
    }
}

internal fun PdfInnhold.tilPdfBestilling(): PdfBestilling? = when (this) {
    is KontrollnotatPdfInnholdNy -> dokumentMal.lagBestilling(this)
    is ForhåndsvarselPdfInnhold -> dokumentMal.lagBestilling(this)
    is InnkallingTilKontrollsamtalePdfInnhold -> dokumentMal.lagBestilling(this)
    is FritekstPdfInnhold -> dokumentMal.lagBestilling(this)
    is KlagePdfInnhold.Oppretthold -> dokumentMal.lagBestiling(this)
    is KlagePdfInnhold.Avvist -> dokumentMal.lagBestiling(this)
    is InnvilgetSøknadsbehandlingPdfInnhold -> dokumentMal.lagBestilling(this)
    is AvvistSøknadVedtakPdfInnhold -> dokumentMal.lagBestilling(this)
    is SkattegrunnlagsPdfInnhold -> dokumentMal.lagBestilling(this)
    is TrukketSøknadPdfInnhold -> dokumentMal.lagBestilling(this)
    is SøknadPdfInnhold -> dokumentMal.lagBestilling(this)
    is AvslagSøknadsbehandlingPdfInnhold -> dokumentMal.lagBestilling(this)
    is AvsluttRevurderingPdfInnhold -> dokumentMal.lagBestilling(this)
    is ForhåndsvarselTilbakekrevingPdfInnhold -> dokumentMal.lagBestilling(this)
    is VedtakVedReguleringPdfInnhold -> dokumentMal.lagBestilling(this)
    is PåminnelseNyStønadsperiodePdfInnhold -> dokumentMal.lagBestilling(this)
    is VedtaksbrevTilbakekrevingsbehandlingPdfInnhold -> dokumentMal.lagBestilling(this)
    is OpphørsvedtakPdfInnhold -> dokumentMal.lagBestilling(this)
    is RevurderingAvInntektPdfInnhold -> dokumentMal.lagBestilling(this)
    else -> null
}
