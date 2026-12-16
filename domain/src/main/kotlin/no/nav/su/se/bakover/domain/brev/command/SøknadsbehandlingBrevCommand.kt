package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningBrev
import dokument.domain.generer.bygger.maler.brev.FormueForBrev
import dokument.domain.generer.bygger.maler.brev.FormueVerdierForBrev
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingAvslagPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingInnvilgelsePdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.brev.beregning.lagSatsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.tilBeregningsperioderForBrev
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import vilkår.common.domain.getDistinkteParagrafer
import vilkår.formue.domain.Formuegrunnlag
import vilkår.formue.domain.Formueverdier

sealed interface SøknadsbehandlingBrevCommand : BrevCommand.MedSaksbehandlerOgAttestant {
    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [SøknadsbehandlingInnvilgelsePdfInnhold]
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
        val bosituasjon: List<Bosituasjon>,
        val fritekst: String,
    ) : SøknadsbehandlingBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val innhold = SøknadsbehandlingInnvilgelsePdfInnhold(
                personalia = personalia,
                periode = beregning.periode,
                harEktefelle = harEktefelle,
                beregning = BeregningBrev(
                    beregningsperioder = beregning.tilBeregningsperioderForBrev(),
                    satsperioder = beregning.lagSatsoversikt(bosituasjon),
                    forventetInntektStørreEnn0 = sakstype == Sakstype.UFØRE && forventetInntektStørreEnn0,
                ),
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                fritekst = fritekst,
                sakstype = sakstype,
            )
            return DokumentTittelOgPdfBestilling(
                tittel = innhold.tittel,
                pdfBestilling = innhold.lagPdfBestilling(),
            )
        }
    }

    /**
     * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [SøknadsbehandlingAvslagPdfInnhold]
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
        val bosituasjon: List<Bosituasjon>,
        val fritekst: String,
    ) : SøknadsbehandlingBrevCommand {
        override fun lagInnholdOgPdfBestilling(
            personalia: PersonaliaPdfInnhold,
            saksbehandler: String,
            attestant: String,
        ): DokumentTittelOgPdfBestilling {
            val avslagsgrunner = avslag.avslagsgrunner
            val innhold = SøknadsbehandlingAvslagPdfInnhold(
                personalia = personalia,
                saksbehandlerNavn = saksbehandler,
                attestantNavn = attestant,
                avslagsgrunner = avslagsgrunner,
                avslagsparagrafer = avslagsgrunner.getDistinkteParagrafer(),
                harFlereAvslagsgrunner = avslagsgrunner.size > 1,
                harEktefelle = avslag.harEktefelle,
                halvGrunnbeløp = avslag.halvtGrunnbeløpPerÅr,
                beregning = avslag.beregning?.let { beregning ->
                    BeregningBrev(
                        beregningsperioder = beregning.tilBeregningsperioderForBrev(),
                        satsperioder = beregning.lagSatsoversikt(bosituasjon),
                        forventetInntektStørreEnn0 = sakstype == Sakstype.UFØRE && forventetInntektStørreEnn0 == true,
                        erAvslag = true,
                    )
                },
                fritekst = fritekst,
                formueVerdier = avslag.formuegrunnlag?.tilFormueForBrev(),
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
