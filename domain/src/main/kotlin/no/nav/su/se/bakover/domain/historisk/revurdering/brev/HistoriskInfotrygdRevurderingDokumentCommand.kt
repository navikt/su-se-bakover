package no.nav.su.se.bakover.domain.historisk.revurdering.brev

import behandling.revurdering.domain.Opphørsgrunn
import behandling.revurdering.domain.getDistinkteParagrafer
import behandling.revurdering.domain.slåSammenForHøyInntektOgSuUnderMinstegrense
import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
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
sealed interface HistoriskInfotrygdRevurderingDokumentCommand : BrevCommand {
    override val saksbehandler: NavIdentBruker.Saksbehandler
    override val attestant: NavIdentBruker.Attestant?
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
        override val dokumenttype: Dokumenttype = Dokumenttype.VEDTAK
        override val brevtype: Brevtype = Brevtype.VEDTAK

        override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = RevurderingAvInntektPdfInnhold(
            sakstype = sakstype,
            personalia = brevPersoner.personalia,
            saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
            attestantNavn = brevPersoner.attestantNavn, // TODO se hentFelles..
            beregningsperioder = beregningsperioder,
            fritekst = fritekst,
            harEktefelle = harEktefelle,
            forventetInntektStørreEnn0 = false,
            satsoversikt = satsoversikt.toBrev(),
            harFradrag = beregningsperioder.harFradrag(),
        )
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
        override val dokumenttype: Dokumenttype = Dokumenttype.VEDTAK
        override val brevtype: Brevtype = Brevtype.VEDTAK

        override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = fromBrevCommand(
            personalia = brevPersoner.personalia,
            saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
            attestantNavn = brevPersoner.attestantNavn,
        )
    }
}

fun HistoriskInfotrygdRevurderingDokumentCommand.Opphør.fromBrevCommand(
    personalia: PersonaliaPdfInnhold,
    saksbehandlerNavn: String,
    attestantNavn: String,
): OpphørsvedtakPdfInnhold {
    val command = this

    val beregningsperioder = if (
        command.opphørsgrunner.contains(Opphørsgrunn.FOR_HØY_INNTEKT) ||
        command.opphørsgrunner.contains(Opphørsgrunn.SU_UNDER_MINSTEGRENSE)
    ) {
        command.beregningsperioder
    } else {
        emptyList()
    }

    return OpphørsvedtakPdfInnhold(
        sakstype = command.sakstype,
        personalia = personalia,
        opphørsgrunner = command.opphørsgrunner.slåSammenForHøyInntektOgSuUnderMinstegrense().map { opphørsgrunn -> opphørsgrunn.tilBrev() },
        avslagsparagrafer = command.opphørsgrunner.getDistinkteParagrafer(),
        harEktefelle = command.harEktefelle,
        beregningsperioder = beregningsperioder,
        harFradrag = beregningsperioder.harFradrag(),
        saksbehandlerNavn = saksbehandlerNavn,
        attestantNavn = attestantNavn,
        fritekst = command.fritekst,
        forventetInntektStørreEnn0 = false,
        halvGrunnbeløp = command.halvtGrunnbeløp,
        opphørsperiode = command.opphørsperiode.tilBrevperiode(),
        satsoversikt = command.satsoversikt.toBrev(),
    )
}
