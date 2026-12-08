package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Viktig informasjonsbrev for å innhente informasjon fra bruker før vi tar en beslutning (revurdering).
 */
data class ForhåndsvarselDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val fritekst: String,
) : BrevCommand.MedSaksbehandler {
    override fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): DokumentTittelOgPdfBestilling {
        val innhold = ForhåndsvarselPdfInnhold(
            sakstype = sakstype,
            personalia = personalia,
            saksbehandlerNavn = saksbehandler,
            fritekst = fritekst,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}
