package dokument.domain.generer

import dokument.domain.generer.bygger.PdfBestilling

interface PdfInnhold {
    val tittel: String
    fun lagPdfBestilling(): PdfBestilling
}
