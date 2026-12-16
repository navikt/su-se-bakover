package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.Innhold
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.avslagsparagrafer
import dokument.domain.generer.bygger.beregning
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.kroner
import dokument.domain.generer.bygger.punktliste
import no.nav.brev.brevbaker.markup.dsl.cell
import no.nav.brev.brevbaker.markup.dsl.column
import no.nav.brev.brevbaker.markup.dsl.header
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.row
import no.nav.brev.brevbaker.markup.dsl.table
import no.nav.brev.brevbaker.markup.outline.Block.Table.ColumnAlignment
import no.nav.brev.brevbaker.markup.outline.Text.FontType
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import vilkår.common.domain.Avslagsgrunn

data class SøknadsbehandlingAvslagPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    override val attestantNavn: String,
    val avslagsgrunner: List<Avslagsgrunn>,
    val avslagsparagrafer: List<Int>,
    val harFlereAvslagsgrunner: Boolean,
    val harEktefelle: Boolean,
    val halvGrunnbeløp: Int,
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val satsoversikt: Satsoversikt?,
    val fritekst: String,
    val forventetInntektStørreEnn0: Boolean?,
    val formueVerdier: FormueForBrev?,
    val sakstype: Sakstype,
) : PdfInnhold.Brev.MedSaksbehandlerOgAttestant {

    override val tittel = TITTEL

    override fun lagPdfBestilling() = vedtakAvslag(this)

    companion object {
        const val TITTEL = "Avslag supplerende stønad"
    }
}

data class FormueForBrev(
    val søkersFormue: FormueVerdierForBrev,
    val epsFormue: FormueVerdierForBrev?,
    val totalt: Int,
)

data class FormueVerdierForBrev(
    val verdiSekundærBoliger: Int,
    val verdiSekundærKjøretøyer: Int,
    val pengerIBanken: Int,
    val depositumskonto: Int,
    val pengerIKontanter: Int,
    val aksjerOgVerdiPapir: Int,
    val pengerSøkerSkyldes: Int,
)

val vedtakAvslag = { pdfInnhold: SøknadsbehandlingAvslagPdfInnhold ->
    vedtaksbrev(
        tittel = "Vi har avslått søknaden din om supplerende stønad",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        paragraph("Vi har avslått fordi:")
        punktliste(
            pdfInnhold.avslagsgrunner.tilPunktliste(
                pdfInnhold.sakstype,
                pdfInnhold.harEktefelle,
                pdfInnhold.halvGrunnbeløp,
            ),
        )
        paragraph(
            "Vedtaket er gjort etter lov om supplerende stønad for personer " +
                "med kort botid i Norge ${avslagsparagrafer(pdfInnhold.avslagsparagrafer)}.",
        )
        if (pdfInnhold.fritekst.isNotEmpty()) fritekst(pdfInnhold.fritekst)
        if (pdfInnhold.avslagsgrunner.contains(Avslagsgrunn.FORMUE)) formueTabell(pdfInnhold)
        if (pdfInnhold.beregningsperioder.isNotEmpty()) {
            beregning(
                sakstype = pdfInnhold.sakstype,
                satsoversikt = pdfInnhold.satsoversikt, // TODO ikke null når beregningsperiode not empty, endre til liste slik som beregningsperioder..
                forventetInntektStørreEnn0 = pdfInnhold.forventetInntektStørreEnn0 == true,
                beregningsperioder = pdfInnhold.beregningsperioder,
                stønadErRedusert = false,
            )
        }
        fellesKlageinfo(pdfInnhold.sakstype)
    }
}

private fun List<Avslagsgrunn>.tilPunktliste(
    sakstype: Sakstype,
    harEktefelle: Boolean,
    halvGrunnbeløp: Int,
) = this.mapNotNull { grunn ->
    val halvG = halvGrunnbeløp.kroner(true)
    when (grunn) {
        Avslagsgrunn.UFØRHET -> listOf("Du har ikke fått vedtak om uføretrygd der vilkårene i folketrygdloven §§ 12-4 til 12-7 er oppfylte.")
        Avslagsgrunn.FLYKTNING -> listOf("Du har ikke status som flyktning etter § 28 i Utlendingsloven.")
        Avslagsgrunn.OPPHOLDSTILLATELSE -> listOf(
            if (sakstype == Sakstype.ALDER) "Du har ikke varig lovlig opphold i Norge." else "Du har ikke lovlig opphold i Norge.",
        )

        Avslagsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE -> listOf("Du er ikke registrert bosatt i Norge.")
        Avslagsgrunn.INNLAGT_PÅ_INSTITUSJON -> listOf("Du oppholder deg på institusjon.")
        Avslagsgrunn.UTENLANDSOPPHOLD_OVER_90_DAGER -> listOf("Du skal oppholde deg utenfor Norge i mer enn 90 dager.")
        Avslagsgrunn.FAMILIEGJENFORENING -> listOf(
            "Du har fått oppholdstillatelse i Norge på grunn av familiegjenforening med barn, barnebarn, nevø " +
                "eller niese. I det første vedtaket ditt om oppholdstillatelse ble det stilt krav til at den du søkte " +
                "gjenforening med, skulle forsørge deg. Selv om dette familiemedlemmet ikke lenger forsørger deg, har du likevel ikke rett til " +
                "supplerende stønad.",
        )

        Avslagsgrunn.ALDERSPENSJON_FOLKETRYGDEN -> listOf(
            "Du utnytter ikke fullt ut din rett til alderspensjon fra folketrygden, " +
                "som er et krav for å kunne få rett til supplerende stønad. " +
                "Dersom du ikke har søkt om alderspensjon, kan du kontakte Nav for å få vurdert om det er aktuelt.",
        )

        Avslagsgrunn.ALDERSPENSJON_ANDRE_NORSKE_PENSJONSORDNINGER -> listOf(
            "Du er registrert som medlem i en tjenestepensjonsordning. Vi har ikke mottatt informasjon om at " +
                "du har fått vedtak fra denne ordningen. Du må ha utnyttet retten til alle pensjoner i Norge og " +
                "utlandet for å få rett til supplerende stønad.",
        )

        Avslagsgrunn.ALDERSPENSJON_UTENLANDSKE_PENSJONSORDNINGER -> listOf(
            "Du har ikke fått vedtak om pensjon fra utlandet, som er et krav for å få rett til supplerende stønad.",
        )

        Avslagsgrunn.FORMUE -> listOf(
            (
                if (harEktefelle) {
                    "Formuen du og ektefellen/samboeren din har til sammen er mer enn halvparten av folketrygdens grunnbeløp. For tiden er dette $halvG kroner."
                } else {
                    "Formuen din er mer enn halvparten av grunnbeløpet, som for tiden er $halvG kroner."
                }
                ) + " Hvis formuen din blir mindre, kan du søke om supplerende stønad på nytt. " +
                "Du kan ikke gi bort formuen din for å få rett til supplerende stønad. " +
                "Derfor må du dokumentere hva du har brukt formuen til hvis du søker på nytt.",
        )

        Avslagsgrunn.PERSONLIG_OPPMØTE -> listOf(
            "Du har ikke møtt personlig på Nav-kontoret, og har ikke dokumentert at du har vært for syk til å møte eller levert fullmakt som gir noen rett til å møte for deg.",
        )

        Avslagsgrunn.FOR_HØY_INNTEKT -> listOf(
            (if (harEktefelle) "Inntekten du og ektefellen/samboeren din har til sammen er for høy." else "Du har for høy inntekt.") +
                " Inntekten er høyere enn det du kan få i supplerende stønad.",
        )

        Avslagsgrunn.SU_UNDER_MINSTEGRENSE -> listOf(
            "Stønaden vi har beregnet til deg er for lav til at den kan utbetales. " +
                "Vi kan ikke utbetale stønad som er under to prosent av den høyeste stønadssatsen.",
        )

        Avslagsgrunn.MANGLENDE_DOKUMENTASJON -> listOf(
            "Du har ikke sendt inn den dokumentasjonen vi har bedt om. Vi har derfor ikke nødvendig " +
                "informasjon for å kunne vurdere om du har rett til supplerende stønad.",
            "Hvis vi mottar den dokumentasjonen vi har bedt om innen klagefristen, vil vi vurdere søknaden på ny.",
        )

        Avslagsgrunn.SØKNAD_MANGLER_DOKUMENTASJON -> null
    }
}

private fun Innhold.formueTabell(pdfInnhold: SøknadsbehandlingAvslagPdfInnhold) {
    val formueVerdier = pdfInnhold.formueVerdier ?: return
    val søker = formuerader(formueVerdier.søkersFormue, medKrForKjøretøyOgBolig = true)
    val eps = formueVerdier.epsFormue?.let { formuerader(it, medKrForKjøretøyOgBolig = false) }
    table {
        header {
            column("Din formue")
            column("", ColumnAlignment.RIGHT)
        }
        søker.forEach { (tekst, verdi) ->
            row {
                cell(tekst)
                cell(verdi)
            }
        }
        if (eps != null) {
            row {
                cell("Ektefelle/samboers formue", FontType.BOLD)
                cell("")
            }
            eps.forEach { (tekst, verdi) ->
                row {
                    cell(tekst)
                    cell(verdi)
                }
            }
        }
        row {
            cell("Totalt", FontType.BOLD)
            cell("${formueVerdier.totalt.kroner()} kr", FontType.BOLD)
        }
    }
}

private fun formuerader(formue: FormueVerdierForBrev, medKrForKjøretøyOgBolig: Boolean): List<Pair<String, String>> {
    val krBoligOgKjøretøy = if (medKrForKjøretøyOgBolig) " kr" else ""
    return listOf(
        Triple("Verdi på bolig, fritidsbolig eller tomt utover vanlig bolig", formue.verdiSekundærBoliger, krBoligOgKjøretøy),
        Triple("Verdi på sekundære kjøretøy", formue.verdiSekundærKjøretøyer, krBoligOgKjøretøy),
        Triple("Penger du har i banken", formue.pengerIBanken, " kr"),
        Triple("Depositumskonto", formue.depositumskonto, " kr"),
        Triple("Penger i kontanter", formue.pengerIKontanter, " kr"),
        Triple("Aksjer, aksjefond eller verdipapirer", formue.aksjerOgVerdiPapir, " kr"),
        Triple("Penger eller verdier noen skylder deg", formue.pengerSøkerSkyldes, " kr"),
    ).mapNotNull { (tekst, verdi, kr) ->
        if (verdi <= 0) return@mapNotNull null
        val minus = if (tekst == "Depositumskonto") "-" else ""
        tekst to "$minus${verdi.kroner()}$kr"
    }
}
