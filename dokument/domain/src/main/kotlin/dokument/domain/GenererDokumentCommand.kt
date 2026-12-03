package dokument.domain

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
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
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold): PdfBestilling
    }

    interface MedSaksbehandler : BrevCommand {
        fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): PdfBestilling
    }

    interface MedSaksbehandlerOgAttestant : BrevCommand {
        fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): PdfBestilling
    }
}
