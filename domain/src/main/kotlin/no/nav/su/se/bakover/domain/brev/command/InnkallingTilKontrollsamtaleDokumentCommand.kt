package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.InnkallingTilKontrollsamtalePdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Viktig informasjonsbrev
 */
data class InnkallingTilKontrollsamtaleDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
) : BrevCommand {
    override val saksbehandler: NavIdentBruker? get() = null
    override val attestant: NavIdentBruker? get() = null
    override val dokumenttype: Dokumenttype = Dokumenttype.INFORMASJON_VIKTIG
    override val brevtype: Brevtype = Brevtype.INNKALLING_KONTROLLSAMTALE

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = InnkallingTilKontrollsamtalePdfInnhold(
        personalia = brevPersoner.personalia,
        sakstype = sakstype,
    )
}
