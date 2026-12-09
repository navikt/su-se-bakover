package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.InnkallingTilKontrollsamtalePdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Viktig informasjonsbrev
 */
data class InnkallingTilKontrollsamtaleDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
) : BrevCommand.BrevUtenSignatur {
    override fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold): DokumentTittelOgPdfBestilling {
        val innhold = InnkallingTilKontrollsamtalePdfInnhold(
            personalia = personalia,
            sakstype = sakstype,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}
