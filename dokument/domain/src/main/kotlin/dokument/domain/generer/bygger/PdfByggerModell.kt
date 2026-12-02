package dokument.domain.generer.bygger

import no.nav.brev.brevbaker.document.DocumentPDFRequest
import no.nav.brev.brevbaker.markup.dsl.ContentBuilder
import no.nav.brev.brevbaker.markup.dsl.OutlineBuilder
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest

sealed interface PdfBestilling {
    data class Brev(val request: LetterPDFRequest) : PdfBestilling
    data class Dokument(val request: DocumentPDFRequest) : PdfBestilling
}

typealias Innhold = OutlineBuilder<ContentBuilder>
