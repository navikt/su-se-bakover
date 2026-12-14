package dokument.domain.generer

import dokument.domain.generer.bygger.PdfBestilling

/**
 * Klasse for å oppbevare alle data til en pdfmal og generere en pdf ved
 * hjelp av [dokument.domain.generer.bygger.PdfBestilling].
 *
 * Hvis dokumentet er et brev vil denne klassen bli opprettet utifra en [dokument.domain.BrevCommand]
 * i [dokument.domain.brev.BrevService] og hvilken interface under [PdfInnhold] som skal utvides skal
 * gjenspeile command slik at bruk av personalia og sakbehandlernavn blir konsekvent:
 * [dokument.domain.BrevCommand.BrevUtenSignatur] =  [PdfInnhold.Brev]
 * [dokument.domain.BrevCommand.MedSaksbehandler] =  [PdfInnhold.Brev.MedSaksbehandler]
 * [dokument.domain.BrevCommand.MedSaksbehandlerOgAttestant] =  [PdfInnhold.Brev.MedSaksbehandlerOgAttestant]
 *
 * For andre dokumenter som søknad, kontrollnotat og skattegrunnlag blir [PdfInnhold] opprettet rett i domenelaget.
 */
interface PdfInnhold {
    val tittel: String
    fun lagPdfBestilling(): PdfBestilling

    interface Brev : PdfInnhold {
        val personalia: PersonaliaPdfInnhold

        interface MedSaksbehandler : Brev {
            val saksbehandlerNavn: String
        }

        interface MedSaksbehandlerOgAttestant : Brev {
            val saksbehandlerNavn: String
            val attestantNavn: String
        }
    }
}
