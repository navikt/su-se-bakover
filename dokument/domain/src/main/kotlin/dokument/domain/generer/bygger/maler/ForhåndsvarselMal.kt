package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.postadresse
import dokument.domain.generer.bygger.punktliste
import dokument.domain.generer.bygger.telefonnummer
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.su.se.bakover.common.domain.sak.Sakstype

data class ForhåndsvarselPdfInnhold(
    val sakstype: Sakstype,
    val personalia: PersonaliaPdfInnhold,
    val saksbehandlerNavn: String,
    val fritekst: String,
) : PdfInnhold {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = forhåndsvarsel(this)

    companion object {
        const val TITTEL = "Varsel om at vi vil ta opp din supplerende stønad til ny vurdering"
    }
}

val forhåndsvarsel = { pdfInnhold: ForhåndsvarselPdfInnhold ->
    val forside = if (pdfInnhold.sakstype == Sakstype.UFØRE) {
        "Ettersendelse til Søknad om supplerende stønad til ufør flyktning"
    } else {
        "Ettersendelse til Søknad om supplerende stønad til personer med kort botid i Norge"
    }
    informasjonsbrev(
        tittel = pdfInnhold.tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
    ) {
        paragraph("Vi har fått opplysninger som gjør det nødvendig å vurdere saken din på nytt.")
        fritekst(pdfInnhold.fritekst)
        title2("Du kan uttale deg i saken")
        paragraph(
            "Før vi gjør vedtak i saken, har du rett til å uttale deg. " +
                "Fristen for å uttale seg er 14 dager etter at du har mottatt dette brevet. " +
                "Uttalelsen bør være skriftlig. " +
                "Du har også som hovedregel rett til å se sakens dokumenter etter bestemmelsene i forvaltningsloven § 18.",
        )
        paragraph("Slik kan du uttale deg:")
        punktliste(
            "Du kan gi tilbakemelding via Nav sin nettside https://www.nav.no/melde. Velg tema «Pensjon» og aktuell tjeneste.",
            "Send en skriftlig uttalelse ved å bruke vedlagte forside ($forside) " +
                "eller du kan sende inn uttalelsen i tjenesten https://www.nav.no/ettersende.",
        )
        paragraph("Du kan få hjelp ved å ringe ${telefonnummer(pdfInnhold.sakstype)} eller henvende deg til Nav-kontoret ditt.")
        title2("Plikt til å melde fra")
        paragraph(
            "Du har i tidligere vedtak blitt orientert om plikten din til å melde fra om endringer i forhold som kan ha betydning for retten til eller størrelsen på ytelsen din.",
        )
        postadresse()
    }
}
