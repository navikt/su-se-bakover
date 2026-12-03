package dokument.domain

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Eies av domenet.
 * Brukes av domenelaget for å definere domenevariablene (typisk det vi har i databasen) i et brev.
 * Ting som Person og navn på ident holdes utenfor, da dette er ting som må hentes ekstern.
 */
// TODO fortsette å utelukke denne for brev? Rename. Eller utvide til å brukes for andre dokumenter? Blir jo kun for oversikt ikke logikk..?
interface GenererDokumentCommand {
    val fødselsnummer: Fnr
    val saksnummer: Saksnummer
    val sakstype: Sakstype
}

sealed interface BrevCommand {
    val fødselsnummer: Fnr
    val saksnummer: Saksnummer
    val sakstype: Sakstype

    interface BrevUtenSignatur : BrevCommand {
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold): Pair<PdfBestilling, PdfInnhold>
    }

    interface MedSaksbehandler : BrevCommand {
        val saksbehandler: NavIdentBruker.Saksbehandler
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): Pair<PdfBestilling, PdfInnhold>
    }

    interface MedSaksbehandlerOgAttestant : BrevCommand {
        val saksbehandler: NavIdentBruker.Saksbehandler
        val attestant: NavIdentBruker.Attestant? // kan være nullable pga forhåndsvisning før attestering
        fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandlerNavn: String,
            attestantNavn: String,
        ): Pair<PdfBestilling, PdfInnhold>
    }
}
