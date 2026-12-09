@file:Suppress("PackageDirectoryMismatch")
// Må ligge i samme pakke som BrevCommand (siden det er et sealed interface), men trenger ikke ligge i samme mappe.

package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.AvvistSøknadVedtakPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr

// Brukes hovedsakling for avvisning etter søknad for tidlig. Skjer bare når bruker har en løpende ytelse som nærmer seg slutt.
data class AvvistSøknadDokumentCommand(
    override val sakstype: Sakstype,
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val fritekst: String,
) : BrevCommand.MedSaksbehandler {
    override fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): DokumentTittelOgPdfBestilling {
        val innhold = AvvistSøknadVedtakPdfInnhold(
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
