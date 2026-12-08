@file:Suppress("PackageDirectoryMismatch")
// Må ligge i samme pakke som BrevCommand (siden det er et sealed interface), men trenger ikke ligge i samme mappe.

package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.TrukketSøknadPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import java.time.LocalDate

/**
 * @param søknadMottatt Datoen Nav mottok søknaden, se [no.nav.su.se.bakover.domain.søknad.Søknad.mottaksdato].
 * For papirsøknad er dette datoen saksbehandler registrerte som mottatt, ikke når søknaden ble registrert i systemet.
 */
data class TrukketSøknadDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    val søknadMottatt: LocalDate,
    val trukketDato: LocalDate,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
) : BrevCommand.MedSaksbehandler {
    override fun lagInnholdOgPdfBestilling(personalia: PersonaliaPdfInnhold, saksbehandler: String): DokumentTittelOgPdfBestilling {
        val innhold = TrukketSøknadPdfInnhold(
            personalia = personalia,
            // TODO PdfBygger ryddejobb: Gi datoSøknadOpprettet nytt navn, datoSøknadMottatt, når PDFGen er faset ut (feltet er kontrakt mot søknadTrukket.hbs)
            datoSøknadOpprettet = søknadMottatt.ddMMyyyy(),
            trukketDato = trukketDato.ddMMyyyy(),
            saksbehandlerNavn = saksbehandler,
            sakstype = sakstype,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}
