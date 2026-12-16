package no.nav.su.se.bakover.domain.historisk.revurdering.brev

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningBrev
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.SatsperiodeBrev
import dokument.domain.generer.bygger.maler.brev.RevurderingEndringPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingOpphørPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.common.domain.Opphørsgrunn
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.common.domain.slåSammenForHøyInntektOgSuUnderMinstegrense

/**
 * Vedtaksbrev for historisk Infotrygd-revurdering.
 * Holdes adskilt fra [no.nav.su.se.bakover.domain.brev.command.RevurderingIverksettBrevCommand],
 * fordi historiske månedsresultater ikke er en ordinær Beregning og ordinær brevflyt ikke skal endres.
 */
sealed interface HistoriskInfotrygdRevurderingBrevCommand : BrevCommand.MedSaksbehandlerOgAttestant {
    val beregningsperioder: List<BeregningsperiodeBrev>
    val fritekst: String
    val harEktefelle: Boolean
    val satsperioder: List<SatsperiodeBrev>

    data class Inntekt(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val beregningsperioder: List<BeregningsperiodeBrev>,
        override val fritekst: String,
        override val harEktefelle: Boolean,
        override val satsperioder: List<SatsperiodeBrev>,
    ) : HistoriskInfotrygdRevurderingBrevCommand {
        override val sakstype: Sakstype = Sakstype.ALDER

        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            // TODO lag satsperioder her ikke i Map til Command
            val innhold = RevurderingEndringPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                beregning = BeregningBrev(
                    beregningsperioder = beregningsperioder,
                    satsperioder = satsperioder,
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

    data class Opphør(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val beregningsperioder: List<BeregningsperiodeBrev>,
        override val fritekst: String,
        override val harEktefelle: Boolean,
        override val satsperioder: List<SatsperiodeBrev>,
        val opphørsgrunner: List<Opphørsgrunn>,
        val opphørsperiode: Periode,
        val halvtGrunnbeløp: Int,
    ) : HistoriskInfotrygdRevurderingBrevCommand {
        override val sakstype: Sakstype = Sakstype.ALDER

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
                    beregningsperioder = beregningsperioder,
                    satsperioder = satsperioder,
                )
            } else {
                null
            }
            val innhold = RevurderingOpphørPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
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
