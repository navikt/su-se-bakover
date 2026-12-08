package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.KlagePdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import java.time.LocalDate

sealed interface KlageDokumentCommand : BrevCommand.MedSaksbehandlerOgAttestant {

    /**
     * Førsteinstansen opprettholder et enkeltvedtak. Da sendes det en innstilling til klageinstansen. Det samme brevet sendes som informasjon til bruker (siden de ikke kan agere på dette er det ikke annotert som viktig).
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
    ) : KlageDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = KlagePdfInnhold.Oppretthold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                klageDato = klageDato.ddMMyyyy(),
                vedtakDato = vedtaksbrevDato?.ddMMyyyy(),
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
     * Når vi avviser en klage sendes det et enkeltvedtak til bruker.
     */
    data class Avvist(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        val fritekst: String,
        val dødsbo: Boolean,
    ) : KlageDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = KlagePdfInnhold.Avvist(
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
