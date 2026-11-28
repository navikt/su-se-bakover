@file:Suppress("PackageDirectoryMismatch")
// Ligger i samme pakke som de andre brevkommandoene, men i mappen for lukking av søknad.

package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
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
) : BrevCommand {
    override val attestant: NavIdentBruker? get() = null
    override val dokumenttype: Dokumenttype = Dokumenttype.INFORMASJON_ANNET
    override val brevtype: Brevtype = Brevtype.SØKNAD_TRUKKET

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = TrukketSøknadPdfInnhold(
        personalia = brevPersoner.personalia,
        // TODO PdfBygger ryddejobb: Gi datoSøknadOpprettet nytt navn, datoSøknadMottatt, når PDFGen er faset ut (feltet er kontrakt mot søknadTrukket.hbs)
        datoSøknadOpprettet = søknadMottatt.ddMMyyyy(),
        trukketDato = trukketDato.ddMMyyyy(),
        saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
        sakstype = sakstype,
    )
}
