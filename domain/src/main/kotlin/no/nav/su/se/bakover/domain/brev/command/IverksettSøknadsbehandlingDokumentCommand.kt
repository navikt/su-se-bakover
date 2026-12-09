package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.harFradrag
import dokument.domain.generer.bygger.maler.AvslagSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.AvslagsgrunnBrev
import dokument.domain.generer.bygger.maler.FormueForBrev
import dokument.domain.generer.bygger.maler.FormueVerdierForBrev
import dokument.domain.generer.bygger.maler.InnvilgetSøknadsbehandlingPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.brev.Satsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.LagBrevinnholdForBeregning
import no.nav.su.se.bakover.domain.brev.toBrev
import vilkår.common.domain.Avslagsgrunn
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.formue.domain.Formuegrunnlag
import vilkår.formue.domain.Formueverdier
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface IverksettSøknadsbehandlingDokumentCommand : BrevCommand.MedSaksbehandlerOgAttestant {
    /**
     * Når vi innvilger en søknad, så sender vi et enkeltvedtak.
     */
    data class Innvilgelse(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        val beregning: Beregning,
        val harEktefelle: Boolean,
        val forventetInntektStørreEnn0: Boolean,
        val satsoversikt: Satsoversikt,
        val fritekst: String,
    ) : IverksettSøknadsbehandlingDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val tildato = beregning.periode.tilOgMed
            val beregningsperioder = LagBrevinnholdForBeregning(beregning).brevInnhold
            val innhold = InnvilgetSøknadsbehandlingPdfInnhold(
                personalia = personalia,
                fradato = beregning.periode.fraOgMed.formatMonthYear(),
                tildato = tildato.formatMonthYear(),
                søkedato = tildato.minusMonths(1).formatMonthYear(),
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
                harEktefelle = harEktefelle,
                beregningsperioder = beregningsperioder,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                satsoversikt = satsoversikt.toBrev(),
                harFradrag = beregningsperioder.harFradrag(),
                sakstype = sakstype,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }

    /**
     * Når vi avslår en søknad, så sender vi et enkeltvedtak.
     */
    data class Avslag(
        override val fødselsnummer: Fnr,
        override val saksnummer: Saksnummer,
        override val sakstype: Sakstype,
        override val saksbehandler: NavIdentBruker.Saksbehandler,
        override val attestant: NavIdentBruker.Attestant?,
        val avslag: behandling.søknadsbehandling.domain.avslag.Avslag,
        // Kun relevant for uføre
        val forventetInntektStørreEnn0: Boolean?,
        val satsoversikt: Satsoversikt?,
        val fritekst: String,
    ) : IverksettSøknadsbehandlingDokumentCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val avslagsgrunner = avslag.avslagsgrunner
            val innhold = AvslagSøknadsbehandlingPdfInnhold(
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                avslagsgrunner = avslagsgrunner.map { it.toBrev() },
                avslagsparagrafer = avslagsgrunner.getDistinkteParagrafer(),
                harFlereAvslagsgrunner = avslagsgrunner.size > 1,
                harEktefelle = avslag.harEktefelle,
                halvGrunnbeløp = avslag.halvtGrunnbeløpPerÅr,
                beregningsperioder = avslag.beregning?.let { LagBrevinnholdForBeregning(it).brevInnhold }
                    ?: emptyList(),

                fritekst = fritekst,
                forventetInntektStørreEnn0 = forventetInntektStørreEnn0,
                formueVerdier = avslag.formuegrunnlag?.tilFormueForBrev(),
                satsoversikt = satsoversikt?.toBrev(),
                sakstype = sakstype,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }
}

fun Formuegrunnlag.tilFormueForBrev(): FormueForBrev {
    return FormueForBrev(
        søkersFormue = this.søkersFormue.tilFormueVerdierForBrev(),
        epsFormue = this.epsFormue?.tilFormueVerdierForBrev(),
        totalt = this.sumFormue(),
    )
}

fun Formueverdier.tilFormueVerdierForBrev(): FormueVerdierForBrev {
    return FormueVerdierForBrev(
        verdiSekundærBoliger = this.verdiEiendommer + this.verdiIkkePrimærbolig,
        verdiSekundærKjøretøyer = this.verdiKjøretøy,
        pengerIBanken = this.innskudd,
        depositumskonto = this.depositumskonto,
        pengerIKontanter = this.kontanter,
        aksjerOgVerdiPapir = this.verdipapir,
        pengerSøkerSkyldes = this.pengerSkyldt,
    )
}

fun Avslagsgrunn.toBrev(): AvslagsgrunnBrev = when (this) {
    Avslagsgrunn.UFØRHET -> AvslagsgrunnBrev.UFØRHET
    Avslagsgrunn.FLYKTNING -> AvslagsgrunnBrev.FLYKTNING
    Avslagsgrunn.OPPHOLDSTILLATELSE -> AvslagsgrunnBrev.OPPHOLDSTILLATELSE
    Avslagsgrunn.PERSONLIG_OPPMØTE -> AvslagsgrunnBrev.PERSONLIG_OPPMØTE
    Avslagsgrunn.FORMUE -> AvslagsgrunnBrev.FORMUE
    Avslagsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE -> AvslagsgrunnBrev.BOR_OG_OPPHOLDER_SEG_I_NORGE
    Avslagsgrunn.FOR_HØY_INNTEKT -> AvslagsgrunnBrev.FOR_HØY_INNTEKT
    Avslagsgrunn.SU_UNDER_MINSTEGRENSE -> AvslagsgrunnBrev.SU_UNDER_MINSTEGRENSE
    Avslagsgrunn.UTENLANDSOPPHOLD_OVER_90_DAGER -> AvslagsgrunnBrev.UTENLANDSOPPHOLD_OVER_90_DAGER
    Avslagsgrunn.INNLAGT_PÅ_INSTITUSJON -> AvslagsgrunnBrev.INNLAGT_PÅ_INSTITUSJON
    Avslagsgrunn.MANGLENDE_DOKUMENTASJON -> AvslagsgrunnBrev.MANGLENDE_DOKUMENTASJON
    Avslagsgrunn.SØKNAD_MANGLER_DOKUMENTASJON -> AvslagsgrunnBrev.SØKNAD_MANGLER_DOKUMENTASJON
    Avslagsgrunn.ALDERSPENSJON_FOLKETRYGDEN -> AvslagsgrunnBrev.ALDERSPENSJON_FOLKETRYGDEN
    Avslagsgrunn.ALDERSPENSJON_ANDRE_NORSKE_PENSJONSORDNINGER -> AvslagsgrunnBrev.ALDERSPENSJON_ANDRE_NORSKE_PENSJONSORDNINGER
    Avslagsgrunn.ALDERSPENSJON_UTENLANDSKE_PENSJONSORDNINGER -> AvslagsgrunnBrev.ALDERSPENSJON_UTENLANDSKE_PENSJONSORDNINGER
    Avslagsgrunn.FAMILIEGJENFORENING -> AvslagsgrunnBrev.FAMILIEGJENFORENING
}

fun LocalDate.formatMonthYear(): String =
    this.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("nb-NO")))
