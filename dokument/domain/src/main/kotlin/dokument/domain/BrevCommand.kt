package dokument.domain

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Eies av domenet.
 * Brukes av domenelaget for å definere domenevariablene (typisk det vi har i databasen) i et brev.
 * Innsamling av data til brev gjøres best før logikk for pdfbygging derfor samles data i BrevCommand før
 * det mappes til [dokument.domain.generer.PdfInnhold].
 * Personalia og navn på saksbehandlere hentes i det brev lages.
 */
sealed interface BrevCommand {
    val fødselsnummer: Fnr
    val saksnummer: Saksnummer
    val sakstype: Sakstype

    interface BrevUtenSignatur : BrevCommand {
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold): DokumentTittelOgPdfBestilling
    }

    interface MedSaksbehandler : BrevCommand {
        val saksbehandler: NavIdentBruker.Saksbehandler
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): DokumentTittelOgPdfBestilling
    }

    interface MedSaksbehandlerOgAttestant : BrevCommand {
        val saksbehandler: NavIdentBruker.Saksbehandler
        val attestant: NavIdentBruker.Attestant? // kan være nullable pga forhåndsvisning før attestering
        fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling
    }
}

data class DokumentTittelOgPdfBestilling(
    val tittel: String,
    val pdfBestilling: PdfBestilling,
)
