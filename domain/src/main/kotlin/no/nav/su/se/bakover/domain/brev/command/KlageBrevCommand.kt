package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KlageAvvistPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KlageOpprettholdPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import java.time.LocalDate

sealed interface KlageBrevCommand : BrevCommand.MedSaksbehandlerOgAttestant {

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [KlageOpprettholdPdfInnhold]
     */
    data class OpprettholdEllerDelvisOmgjøring(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        val fritekst: String,
        val klageDato: LocalDate,
        val vedtaksbrevDato: LocalDate?,
        val dødsbo: Boolean,
    ) : KlageBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = KlageOpprettholdPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                klageDato = klageDato,
                vedtakDato = vedtaksbrevDato,
                saksnummer = saksnummer.nummer,
                dødsbo = dødsbo,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [KlageAvvistPdfInnhold]
     */
    data class Avvist(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        val fritekst: String,
        val dødsbo: Boolean,
    ) : KlageBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = KlageAvvistPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                saksnummer = saksnummer.nummer,
                dødsbo = dødsbo,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }
}
