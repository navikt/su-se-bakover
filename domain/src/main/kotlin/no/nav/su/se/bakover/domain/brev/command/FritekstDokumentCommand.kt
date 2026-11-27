package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.Brevtype
import dokument.domain.Distribusjonstype
import dokument.domain.generer.BrevmalCommand
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.Felles
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.FritekstPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Et generelt fritekstbrev som knyttes til selve saken og ikke en spesifikk behandling (innholdet er saksbehandlergenerert og kan være knyttet til hva som helst).
 */
data class FritekstDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val brevTittel: String,
    val fritekst: String,
    val distribusjonstype: Distribusjonstype,
) : BrevmalCommand {
    override val attestant: NavIdentBruker? get() = null

    // Fritekstbrevet finnes i tre varianter, én per distribusjonstype. Innholdet er det samme.
    override val dokumenttype: Dokumenttype
        get() = when (distribusjonstype) {
            Distribusjonstype.VEDTAK -> Dokumenttype.VEDTAK
            Distribusjonstype.VIKTIG -> Dokumenttype.INFORMASJON_VIKTIG
            Distribusjonstype.ANNET -> Dokumenttype.INFORMASJON_ANNET
        }
    override val brevtype: Brevtype
        get() = when (distribusjonstype) {
            Distribusjonstype.VEDTAK -> Brevtype.FRITEKST_VEDTAK
            Distribusjonstype.VIKTIG -> Brevtype.FRITEKST_VIKTIG
            Distribusjonstype.ANNET -> Brevtype.FRITEKST_ANNET
        }

    override fun lagInnhold(felles: Felles): PdfInnhold = FritekstPdfInnhold(
        sakstype = sakstype,
        personalia = felles.personalia,
        saksbehandlerNavn = felles.saksbehandlerNavn,
        tittel = brevTittel,
        fritekst = fritekst,
    )
}
