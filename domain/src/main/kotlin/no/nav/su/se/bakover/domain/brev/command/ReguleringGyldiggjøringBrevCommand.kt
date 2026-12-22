package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningBrev
import dokument.domain.generer.bygger.maler.brev.ReguleringGyldiggjøringPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.brev.beregning.lagSatsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.tilBeregningsperioderForBrev
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import java.time.LocalDate

data class ReguleringGyldiggjøringBrevCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    val fraOgMed: LocalDate,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    override val attestant: NavIdentBruker.Attestant?,
    val beregning: Beregning,
    val forventetInntektStørreEnn0: Boolean,
    val bosituasjon: List<Bosituasjon>,
) : BrevCommand.MedSaksbehandlerOgAttestant {
    override fun lagInnholdOgPdfBestilling(
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String,
        attestant: String,
    ): DokumentTittelOgPdfBestilling {
        val innhold = ReguleringGyldiggjøringPdfInnhold(
            sakstype = sakstype,
            fraOgMed = fraOgMed,
            personalia = personalia,
            saksbehandlerNavn = saksbehandler,
            beregning = BeregningBrev(
                beregningsperioder = beregning.tilBeregningsperioderForBrev(),
                satsperioder = beregning.lagSatsoversikt(bosituasjon),
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
            ),
            attestantNavn = attestant,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}
