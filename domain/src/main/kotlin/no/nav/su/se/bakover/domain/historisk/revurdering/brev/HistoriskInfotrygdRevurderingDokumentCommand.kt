package no.nav.su.se.bakover.domain.historisk.revurdering.brev

import behandling.revurdering.domain.Opphørsgrunn
import behandling.revurdering.domain.getDistinkteParagrafer
import behandling.revurdering.domain.slåSammenForHøyInntektOgSuUnderMinstegrense
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.harFradrag
import dokument.domain.generer.bygger.maler.OpphørsvedtakPdfInnhold
import dokument.domain.generer.bygger.maler.RevurderingAvInntektPdfInnhold
import dokument.domain.generer.bygger.tilBrevperiode
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.Satsoversikt
import no.nav.su.se.bakover.domain.brev.command.tilBrev
import no.nav.su.se.bakover.domain.brev.toBrev

/**
 * Vedtaksbrev for historisk Infotrygd-revurdering. Holdes adskilt fra IverksettRevurderingDokumentCommand,
 * fordi historiske månedsresultater ikke er en ordinær Beregning og ordinær brevflyt ikke skal endres.
 */
sealed interface HistoriskInfotrygdRevurderingDokumentCommand : BrevCommand.MedSaksbehandlerOgAttestant {
    val beregningsperioder: List<BeregningsperiodeBrev>
    val fritekst: String
    val harEktefelle: Boolean
    val satsoversikt: Satsoversikt

    data class Inntekt(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        override val beregningsperioder: List<BeregningsperiodeBrev>,
        override val fritekst: String,
        override val harEktefelle: Boolean,
        override val satsoversikt: Satsoversikt,
    ) : HistoriskInfotrygdRevurderingDokumentCommand {
        override val sakstype: Sakstype = Sakstype.ALDER

        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = RevurderingAvInntektPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                beregningsperioder = beregningsperioder,
                fritekst = fritekst,
                harEktefelle = harEktefelle,
                forventetInntektStørreEnn0 = false,
                satsoversikt = satsoversikt.toBrev(),
                harFradrag = beregningsperioder.harFradrag(),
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
        override val satsoversikt: Satsoversikt,
        val opphørsgrunner: List<Opphørsgrunn>,
        val opphørsperiode: Periode,
        val halvtGrunnbeløp: Int,
    ) : HistoriskInfotrygdRevurderingDokumentCommand {
        override val sakstype: Sakstype = Sakstype.ALDER

        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val brevperioder = if (
                opphørsgrunner.contains(Opphørsgrunn.FOR_HØY_INNTEKT) ||
                opphørsgrunner.contains(Opphørsgrunn.SU_UNDER_MINSTEGRENSE)
            ) {
                beregningsperioder
            } else {
                emptyList()
            }
            val innhold = OpphørsvedtakPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                opphørsgrunner = opphørsgrunner.slåSammenForHøyInntektOgSuUnderMinstegrense().map { it.tilBrev() },
                avslagsparagrafer = opphørsgrunner.getDistinkteParagrafer(),
                harEktefelle = harEktefelle,
                beregningsperioder = brevperioder,
                harFradrag = brevperioder.harFradrag(),
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                forventetInntektStørreEnn0 = false,
                halvGrunnbeløp = halvtGrunnbeløp,
                opphørsperiode = opphørsperiode.tilBrevperiode(),
                satsoversikt = satsoversikt.toBrev(),
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }
}
