package dokument.domain

import arrow.core.Either
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.domain.PdfA

interface PensjonPdfByggerKlient {
    fun lagPdf(bestilling: PdfBestilling): Either<PdfByggerKlientFeil, PdfA>
}
object PdfByggerKlientFeil
