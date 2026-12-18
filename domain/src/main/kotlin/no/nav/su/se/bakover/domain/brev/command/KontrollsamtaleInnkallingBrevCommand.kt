package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KontrollsamtaleInnkallingPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.person.Fnr

/**
 * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [KontrollsamtaleInnkallingPdfInnhold]
 */
data class KontrollsamtaleInnkallingBrevCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
) : BrevCommand.BrevUtenSignatur {
    override fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold): DokumentTittelOgPdfBestilling {
        val innhold = KontrollsamtaleInnkallingPdfInnhold(
            personalia = personalia,
            sakstype = sakstype,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}
