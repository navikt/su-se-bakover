package no.nav.su.se.bakover.domain.brev.command

import behandling.revurdering.domain.Opphørsgrunn
import behandling.revurdering.domain.getDistinkteParagrafer
import behandling.revurdering.domain.slåSammenForHøyInntektOgSuUnderMinstegrense
import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.harFradrag
import dokument.domain.generer.bygger.maler.OpphørsgrunnBrev
import dokument.domain.generer.bygger.maler.OpphørsvedtakPdfInnhold
import dokument.domain.generer.bygger.maler.RevurderingAvInntektPdfInnhold
import dokument.domain.generer.bygger.tilBrevperiode
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.Satsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.LagBrevinnholdForBeregning
import no.nav.su.se.bakover.domain.brev.toBrev

sealed interface IverksettRevurderingDokumentCommand : BrevCommand.MedSaksbehandlerOgAttestant {

    val beregning: Beregning
    val fritekst: String?
    val harEktefelle: Boolean
    val forventetInntektStørreEnn0: Boolean

    /**
     * Når vi revurderer en sak, så sender vi et enkeltvedtak.
     * Merk at saksbehandler kan overstyre dette valget, slik at vi ikke sender brev til bruker.
     */
    data class Inntekt(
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
    ) : IverksettRevurderingDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val beregningsperioder = LagBrevinnholdForBeregning(beregning).brevInnhold
            val innhold = RevurderingAvInntektPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                beregningsperioder = beregningsperioder,
                fritekst = fritekst,
                harEktefelle = harEktefelle,
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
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
    ) : IverksettRevurderingDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val beregningsperioder = if (
                opphørsgrunner.contains(Opphørsgrunn.FOR_HØY_INNTEKT) ||
                opphørsgrunner.contains(Opphørsgrunn.SU_UNDER_MINSTEGRENSE)
            ) {
                LagBrevinnholdForBeregning(beregning).brevInnhold
            } else {
                emptyList()
            }
            val innhold = OpphørsvedtakPdfInnhold(
                sakstype = sakstype,
                personalia = personalia,
                // Hvis både FOR_HØY_INNTEKT og SU_UNDER_MINSTEGRENSE, ønsker vi kun FOR_HØY_INNTEKT
                opphørsgrunner = opphørsgrunner.slåSammenForHøyInntektOgSuUnderMinstegrense().map { it.tilBrev() },
                avslagsparagrafer = opphørsgrunner.getDistinkteParagrafer(),
                harEktefelle = harEktefelle,
                beregningsperioder = beregningsperioder,
                harFradrag = beregningsperioder.harFradrag(),
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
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

fun Opphørsgrunn.tilBrev(): OpphørsgrunnBrev {
    return when (this) {
        Opphørsgrunn.FOR_HØY_INNTEKT -> OpphørsgrunnBrev.FOR_HØY_INNTEKT
        Opphørsgrunn.SU_UNDER_MINSTEGRENSE -> OpphørsgrunnBrev.SU_UNDER_MINSTEGRENSE
        Opphørsgrunn.UTENLANDSOPPHOLD -> OpphørsgrunnBrev.UTENLANDSOPPHOLD
        Opphørsgrunn.MANGLENDE_DOKUMENTASJON -> OpphørsgrunnBrev.MANGLENDE_DOKUMENTASJON
        Opphørsgrunn.OPPHOLDSTILLATELSE -> OpphørsgrunnBrev.OPPHOLDSTILLATELSE
        Opphørsgrunn.FLYKTNING -> OpphørsgrunnBrev.FLYKTNING
        Opphørsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE -> OpphørsgrunnBrev.BOR_OG_OPPHOLDER_SEG_I_NORGE
        Opphørsgrunn.PERSONLIG_OPPMØTE -> OpphørsgrunnBrev.PERSONLIG_OPPMØTE
        Opphørsgrunn.INNLAGT_PÅ_INSTITUSJON -> OpphørsgrunnBrev.INNLAGT_PÅ_INSTITUSJON
        Opphørsgrunn.ALDERSPENSJON -> OpphørsgrunnBrev.ALDERSPENSJON
        Opphørsgrunn.FAMILIEGJENFORENING -> OpphørsgrunnBrev.FAMILIEGJENFORENING
        Opphørsgrunn.UFØRHET -> OpphørsgrunnBrev.UFØRHET
        Opphørsgrunn.FORMUE -> OpphørsgrunnBrev.FORMUE
    }
}
