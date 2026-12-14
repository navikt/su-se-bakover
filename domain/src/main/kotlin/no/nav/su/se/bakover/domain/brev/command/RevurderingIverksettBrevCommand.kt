package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingInnvilgelsePdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingOpphørPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.Satsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.tilBeregningsperioderForBrev
import no.nav.su.se.bakover.domain.brev.toBrev
import vilkår.common.domain.Opphørsgrunn
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.common.domain.slåSammenForHøyInntektOgSuUnderMinstegrense

sealed interface RevurderingIverksettBrevCommand : BrevCommand.MedSaksbehandlerOgAttestant {

    val beregning: Beregning
    val fritekst: String?
    val harEktefelle: Boolean
    val forventetInntektStørreEnn0: Boolean

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [RevurderingInnvilgelsePdfInnhold]
     */
    data class Innvilgelse(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val beregning: Beregning,
        override val fritekst: String?,
        override val harEktefelle: Boolean,
        override val forventetInntektStørreEnn0: Boolean,
        // TODO jah: Satsoversikt er en Dto og bør ikke ligge i domenet. Vi bør heller ha en egen klasse for å representere dette i domenet.
        val satsoversikt: Satsoversikt,
    ) : RevurderingIverksettBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val beregningsperioder = beregning.tilBeregningsperioderForBrev()
            val innhold = RevurderingInnvilgelsePdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                beregningsperioder = beregningsperioder,
                fritekst = fritekst,
                harEktefelle = harEktefelle,
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
                satsoversikt = satsoversikt.toBrev(),
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [RevurderingOpphørPdfInnhold]
     */
    data class Opphør(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val beregning: Beregning,
        override val forventetInntektStørreEnn0: Boolean,
        override val harEktefelle: Boolean,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val fritekst: String?,
        val opphørsgrunner: List<Opphørsgrunn>,
        val opphørsperiode: Periode,
        val satsoversikt: Satsoversikt,
        val halvtGrunnbeløp: Int,
    ) : RevurderingIverksettBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val beregningsperioder = if (
                opphørsgrunner.contains(Opphørsgrunn.FOR_HØY_INNTEKT) ||
                opphørsgrunner.contains(Opphørsgrunn.SU_UNDER_MINSTEGRENSE)
            ) {
                beregning.tilBeregningsperioderForBrev()
            } else {
                emptyList()
            }
            val innhold = RevurderingOpphørPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                // Hvis både FOR_HØY_INNTEKT og SU_UNDER_MINSTEGRENSE, ønsker vi kun FOR_HØY_INNTEKT
                opphørsgrunner = opphørsgrunner.slåSammenForHøyInntektOgSuUnderMinstegrense(),
                avslagsparagrafer = opphørsgrunner.getDistinkteParagrafer(),
                harEktefelle = harEktefelle,
                beregningsperioder = beregningsperioder,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
                halvGrunnbeløp = halvtGrunnbeløp,
                opphørsperiode = opphørsperiode,
                satsoversikt = satsoversikt.toBrev(),
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }
}
