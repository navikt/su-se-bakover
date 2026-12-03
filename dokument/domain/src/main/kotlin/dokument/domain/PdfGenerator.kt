package dokument.domain

import arrow.core.Either
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.domain.PdfA

interface PdfGenerator {
    fun genererPdf(pdfInnhold: PdfInnhold): Either<KunneIkkeGenererePdf, PdfA>
    fun genererPdf(bestilling: PdfBestilling): Either<KunneIkkeGenererePdf, PdfA>
}

data object KunneIkkeGenererePdf
