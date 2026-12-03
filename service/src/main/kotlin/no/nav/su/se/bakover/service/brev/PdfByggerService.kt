package no.nav.su.se.bakover.service.brev

import arrow.core.Either
import dokument.domain.KunneIkkeGenererePdf
import dokument.domain.PdfGenerator
import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.generer.PdfInnhold
import no.nav.su.se.bakover.common.domain.PdfA
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class PdfByggerService(
    val klient: PensjonPdfByggerKlient,
    private val log: Logger = LoggerFactory.getLogger(PdfByggerService::class.java),
) : PdfGenerator {
    override fun genererPdf(pdfInnhold: PdfInnhold): Either<KunneIkkeGenererePdf, PdfA> {
        val bestilling = pdfInnhold.lagPdfBestilling()
        return klient.lagPdf(bestilling).mapLeft {
            log.error("Kunne ikke generere PDF med pdf-bygger for innholdstype ${pdfInnhold.javaClass.name}.")
            KunneIkkeGenererePdf
        }
    }
}
