package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningBrev
import dokument.domain.generer.bygger.maler.brev.RevurderingEndringPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingOpphørPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.beregning.lagSatsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.tilBeregningsperioderForBrev
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import vilkår.common.domain.Opphørsgrunn
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.common.domain.slåSammenForHøyInntektOgSuUnderMinstegrense

sealed interface RevurderingIverksettBrevCommand : BrevCommand.MedSaksbehandlerOgAttestant {

    val beregning: Beregning
    val fritekst: String?
    val harEktefelle: Boolean
    val forventetInntektStørreEnn0: Boolean

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [RevurderingEndringPdfInnhold]
     */
    data class Endring(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val beregning: Beregning,
        override val fritekst: String?,
        override val harEktefelle: Boolean,
        override val forventetInntektStørreEnn0: Boolean,
        val bosituasjon: List<Bosituasjon>,
    ) : RevurderingIverksettBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = RevurderingEndringPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                beregning = BeregningBrev(
                    beregningsperioder = beregning.tilBeregningsperioderForBrev(),
                    satsperioder = beregning.lagSatsoversikt(bosituasjon),
                    forventetInntektStørreEnn0 = sakstype == Sakstype.UFØRE && forventetInntektStørreEnn0,
                ),
                fritekst = fritekst,
                harEktefelle = harEktefelle,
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
        val bosituasjon: List<Bosituasjon>,
        val opphørsgrunner: List<Opphørsgrunn>,
        val opphørsperiode: Periode,
        val halvtGrunnbeløp: Int,
    ) : RevurderingIverksettBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val beregningIBrev = if (
                opphørsgrunner.contains(Opphørsgrunn.FOR_HØY_INNTEKT) ||
                opphørsgrunner.contains(Opphørsgrunn.SU_UNDER_MINSTEGRENSE)
            ) {
                BeregningBrev(
                    beregningsperioder = beregning.tilBeregningsperioderForBrev(),
                    satsperioder = beregning.lagSatsoversikt(bosituasjon),
                    forventetInntektStørreEnn0 = sakstype == Sakstype.UFØRE && forventetInntektStørreEnn0,
                )
            } else {
                null
            }
            val innhold = RevurderingOpphørPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                // Hvis både FOR_HØY_INNTEKT og SU_UNDER_MINSTEGRENSE, ønsker vi kun FOR_HØY_INNTEKT
                opphørsgrunner = opphørsgrunner.slåSammenForHøyInntektOgSuUnderMinstegrense(),
                avslagsparagrafer = opphørsgrunner.getDistinkteParagrafer(),
                harEktefelle = harEktefelle,
                beregning = beregningIBrev,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                halvGrunnbeløp = halvtGrunnbeløp,
                opphørsperiode = opphørsperiode,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }
}
