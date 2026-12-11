package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.harFradrag
import dokument.domain.generer.bygger.maler.AvslagSøknadsbehandlingPdfInnhold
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
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.formue.domain.Formuegrunnlag
import vilkår.formue.domain.Formueverdier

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
            val beregningsperioder = LagBrevinnholdForBeregning(beregning).brevInnhold
            val innhold = InnvilgetSøknadsbehandlingPdfInnhold(
                personalia = personalia,
                periode = beregning.periode,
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
                avslagsgrunner = avslagsgrunner,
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
