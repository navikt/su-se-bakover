package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.Innhold
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.avslagsparagrafer
import dokument.domain.generer.bygger.beregning
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fraOgMedTilOgMed
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.punktliste
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.common.domain.Opphørsgrunn

data class OpphørsvedtakPdfInnhold(
    val sakstype: Sakstype,
    val personalia: PersonaliaPdfInnhold,
    val opphørsgrunner: List<Opphørsgrunn>,
    val avslagsparagrafer: List<Int>,
    val harEktefelle: Boolean,
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val saksbehandlerNavn: String,
    val attestantNavn: String,
    val fritekst: String?,
    val forventetInntektStørreEnn0: Boolean,
    val halvGrunnbeløp: Int,
    val opphørsperiode: Periode,
    val satsoversikt: SatsoversiktBrev,
    val harFradrag: Boolean,
) : PdfInnhold {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = opphørsvedtak(this)

    companion object {
        const val TITTEL = "Vedtak om opphør av supplerende stønad"
    }
}

val opphørsvedtak = { pdfInnhold: OpphørsvedtakPdfInnhold ->
    vedtaksbrev(
        tittel = pdfInnhold.tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        if (pdfInnhold.opphørsgrunner.contains(Opphørsgrunn.FAMILIEGJENFORENING)) {
            paragraph("Vi har opphørt stønaden din fordi oppholdstillatelsen din ikke gir deg rett til supplerende stønad.")
        } else {
            paragraph("Vi har opphørt fordi:")
            opphørsgrunner(pdfInnhold)
            paragraph(
                "Stønaden din blir opphørt i perioden ${pdfInnhold.opphørsperiode.fraOgMedTilOgMed()}.",
            )
            paragraph(
                "Vedtaket er gjort etter lov om supplerende stønad for personer " +
                    "med kort botid i Norge ${avslagsparagrafer(pdfInnhold.avslagsparagrafer)}.",
            )
        }

        pdfInnhold.fritekst?.let { tekst ->
            fritekst(tekst)
        }

        if (pdfInnhold.beregningsperioder.isNotEmpty()) {
            beregning(
                sakstype = pdfInnhold.sakstype,
                satsoversikt = pdfInnhold.satsoversikt,
                stønadErRedusert = pdfInnhold.harFradrag,
                forventetInntektStørreEnn0 = pdfInnhold.forventetInntektStørreEnn0,
                beregningsperioder = pdfInnhold.beregningsperioder,
            )
        }
        fellesKlageinfo(pdfInnhold.sakstype)
    }
}

fun Innhold.opphørsgrunner(data: OpphørsvedtakPdfInnhold) {
    val harEktefelle = data.harEktefelle
    val halvG = data.halvGrunnbeløp.toString()
    val punkter = data.opphørsgrunner.mapNotNull { grunn ->
        when (grunn) {
            Opphørsgrunn.UFØRHET -> listOf("Vi har mottatt opplysninger om at uføretrygden din er opphørt etter paragrafene 12-4 til 12-7.")
            Opphørsgrunn.FOR_HØY_INNTEKT -> listOf(
                if (harEktefelle) {
                    "Nye opplysninger viser at inntekten du og ektefellen/samboeren din har til sammen er for høy."
                } else {
                    "Nye opplysninger viser at du har for høy inntekt."
                },
            )
            Opphørsgrunn.SU_UNDER_MINSTEGRENSE -> listOf(
                "Ny beregning av stønaden viser at den er for lav til at den kan utbetales. " +
                    "Vi kan ikke utbetale stønad som er under to prosent av den høyeste stønadssatsen.",
            )
            Opphørsgrunn.UTENLANDSOPPHOLD -> listOf("Vi har opphørt fordi du har vært eller planlagt å være mer enn 90 dager i utlandet.")
            Opphørsgrunn.FORMUE -> listOf(
                if (harEktefelle) {
                    "Nye opplysninger viser at formuen du og ektefellen/samboeren din har til sammen er mer enn halvparten av " +
                        "folketrygdens grunnbeløp. For tiden er dette $halvG kroner."
                } else {
                    "Nye opplysninger viser at formuen din er mer enn halvparten av folketrygdens grunnbeløp, som for tiden er $halvG kroner."
                },
                "Hvis formuen blir mindre, kan du søke om supplerende stønad på nytt. " +
                    "Du kan ikke gi bort formuen for å få rett til supplerende stønad. " +
                    "Derfor må du dokumentere hva formuen er brukt til hvis du søker på nytt.",
            )
            Opphørsgrunn.MANGLENDE_DOKUMENTASJON -> listOf(
                "Du har ikke levert nødvendig dokumentasjon for at vi kan vurdere om du fortsatt har rett til supplerende stønad.",
            )
            Opphørsgrunn.FLYKTNING -> listOf(
                "Nye opplysninger viser at du ikke er registrert som flyktning etter utlendingsloven § 28. Vi har " +
                    "derfor opphørt din stønad som ufør flyktning.",
            )
            Opphørsgrunn.OPPHOLDSTILLATELSE -> listOf("Nye opplysninger viser at du ikke har lovlig opphold i Norge.")
            Opphørsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE -> listOf("Nye opplysninger viser at du ikke oppholder deg fast i Norge.")
            Opphørsgrunn.PERSONLIG_OPPMØTE -> listOf(
                "Nye opplysninger viser at du ikke møtte personlig når du søkte om supplerende stønad eller ved kontrollsamtale.",
            )
            Opphørsgrunn.INNLAGT_PÅ_INSTITUSJON -> listOf("Nye opplysninger viser at du er innlagt på institusjon.")
            Opphørsgrunn.ALDERSPENSJON -> listOf(
                "Du har ikke fullt ut benyttet deg av retten til pensjon fra folketrygden eller andre norske eller utenlandske ordninger.",
            )
            Opphørsgrunn.FAMILIEGJENFORENING -> null
        }
    }
    punktliste(punkter)
}
