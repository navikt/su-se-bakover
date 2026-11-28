package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.AvsluttRevurderingPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Dersom man avslutter en forhåndsvarslet revurdering, så sender vi et brev som informerer om at de kan se bort fra forhåndsvarselet.
 * Dette er et informasjonsbrev og ikke et enkeltvedtak.
 */
data class AvsluttRevurderingDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val fritekst: String?,
) : BrevCommand {
    override val attestant: NavIdentBruker? get() = null
    override val dokumenttype: Dokumenttype = Dokumenttype.INFORMASJON_ANNET
    override val brevtype: Brevtype = Brevtype.REVURDERING_AVSLUTTET

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = AvsluttRevurderingPdfInnhold(
        sakstype = sakstype,
        personalia = brevPersoner.personalia,
        saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
        fritekst = fritekst,
    )
}
