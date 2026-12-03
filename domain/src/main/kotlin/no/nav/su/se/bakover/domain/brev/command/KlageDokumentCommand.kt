package no.nav.su.se.bakover.domain.brev.command

import dokument.domain.BrevCommand
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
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
            saksbehandlerNavn: String,
            attestantNavn: String,
        ): Pair<PdfBestilling, PdfInnhold> {
            val innhold = KlagePdfInnhold.Oppretthold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandlerNavn,
                attestantNavn = attestantNavn,
                fritekst = fritekst,
                klageDato = klageDato.ddMMyyyy(),
                vedtakDato = vedtaksbrevDato?.ddMMyyyy(),
                saksnummer = saksnummer.nummer,
                dødsbo = dødsbo,
            )
            return innhold.lagPdfBestilling() to innhold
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
            saksbehandlerNavn: String,
            attestantNavn: String,
        ): Pair<PdfBestilling, PdfInnhold> {
            val innhold = KlagePdfInnhold.Avvist(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandlerNavn,
                attestantNavn = attestantNavn,
                fritekst = fritekst,
                saksnummer = saksnummer.nummer,
                dødsbo = dødsbo,
            )
            return innhold.lagPdfBestilling() to innhold
        }
    }
}
