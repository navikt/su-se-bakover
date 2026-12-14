package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.PdfBestilling
import dokument.domain.generer.bygger.dagOgMåned
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.postadresse
import dokument.domain.generer.bygger.rettTilInnsyn
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

sealed interface KlagePdfInnhold : PdfInnhold.Brev.MedSaksbehandlerOgAttestant {
    data class Oppretthold(
        override val personalia: PersonaliaPdfInnhold,
        override val saksbehandlerNavn: String,
        override val attestantNavn: String,
        val sakstype: Sakstype,
        val saksnummer: Long,
        val fritekst: String,
        val klageDato: LocalDate,
        val vedtakDato: LocalDate?,
        val dødsbo: Boolean,
    ) : KlagePdfInnhold {
        override val tittel = TITTEL

        override fun lagPdfBestilling(): PdfBestilling.Brev = sendtTilKlageinstans(this)

        companion object {
            const val TITTEL = "Oversendelsesbrev til klager"
        }
    }

    data class Avvist(
        override val personalia: PersonaliaPdfInnhold,
        override val saksbehandlerNavn: String,
        override val attestantNavn: String,
        val sakstype: Sakstype,
        val saksnummer: Long,
        val fritekst: String,
        val dødsbo: Boolean,
    ) : KlagePdfInnhold {
        override val tittel = TITTEL

        override fun lagPdfBestilling() = avvistKlage(this)

        companion object {
            const val TITTEL = "Avvist klage"
        }
    }
}

val sendtTilKlageinstans = { pdfInnhold: KlagePdfInnhold.Oppretthold ->
    val vedtakDato = pdfInnhold.vedtakDato?.dagOgMåned() ?: ""
    // Dette brevet er ikke formelt et vedtak siden behandlingen videreføres hos klageinstans.
    // Til tross for det så har behandlingen i su-app en attestant og for å få attestant
    // med i signaturen krever PdfBygger brevtype vedtak.
    vedtaksbrev(
        tittel = "Vi har sendt saken til Nav Klageinstans",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        paragraph("Fødselsnummer: ${pdfInnhold.personalia.fødselsnummer}")
        if (pdfInnhold.dødsbo) {
            paragraph(
                "Vi har mottatt klage på vedtaket om supplerende stønad $vedtakDato, og kommet " +
                    "frem til at det ikke endres. Nav Klageinstans skal derfor vurdere saken på nytt.",
            )
            paragraph("Informasjon om saksbehandlingstid finner boet på www.nav.no.")
            title2("Dette har vi lagt vekt på i vurderingen vår")
            paragraph(
                "Vi viser til vedtak av $vedtakDato og klagen på dette vedtaket som vi mottok ${pdfInnhold.klageDato.dagOgMåned()}.",
            )
            fritekst(pdfInnhold.fritekst)
            paragraph(
                "Har boet nye opplysninger eller ønsker å komme med en uttalelse, kontakt Nav " +
                    "Klageinstans på www.nav.no eller på telefon 21 07 17 30.",
            )
            rettTilInnsyn(true)
            title2("Har boet spørsmål?")
            paragraph(
                "Boet finner nyttig informasjon på www.nav.no",
            )
            paragraph(
                "Hvis boet ikke finner svar på spørsmålet, kontakt oss gjerne via kanalene som oppgis på www.nav.no/kontaktoss. " +
                    "Boet kan også kontakte Nav Klageinstans på telefon 21 07 17 30.",
            )
        } else {
            paragraph(
                "Vi har mottatt klagen din på vedtaket om supplerende stønad $vedtakDato, og kommet " +
                    "frem til at det ikke endres. Nav Klageinstans skal derfor vurdere saken din på nytt.",
            )
            paragraph("Informasjon om saksbehandlingstid finner du på www.nav.no.")
            title2("Dette har vi lagt vekt på i vurderingen vår")
            paragraph(
                "Vi viser til vedtak av $vedtakDato og klagen din på dette vedtaket som vi mottok ${pdfInnhold.klageDato.dagOgMåned()}.",
            )
            fritekst(pdfInnhold.fritekst)
            paragraph(
                "Har du nye opplysninger eller ønsker å uttale deg, kontakt Nav " +
                    "Klageinstans på www.nav.no eller på telefon 21 07 17 30.",
            )
            rettTilInnsyn(false)
            title2("Har du spørsmål?")
            paragraph(
                "Du finner nyttig informasjon på " +
                    if (pdfInnhold.sakstype == Sakstype.ALDER) "www.nav.no/supplerende-stonad-over-67." else "www.nav.no/supplerende-stonad-flyktninger.",
            )
            paragraph(
                "Kontakt gjerne Nav Klageinstans på www.nav.no eller på telefon 21 07 17 30. " +
                    "Hvis du oppgir fødselsnummeret ditt når du tar kontakt med Nav, kan de " +
                    "lettere gi deg rask og god hjelp.",
            )
        }
        postadresse()
    }
}
val avvistKlage = { pdfInnhold: KlagePdfInnhold.Avvist ->
    val tittel = if (pdfInnhold.dødsbo) {
        "Nav har avvist dødsboets klage"
    } else {
        "Nav har avvist klagen din"
    }
    vedtaksbrev(
        tittel = tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
        dødsbo = pdfInnhold.dødsbo,
    ) {
        fritekst(pdfInnhold.fritekst)
        fellesKlageinfo(pdfInnhold.sakstype, dødsbo = pdfInnhold.dødsbo)
    }
}
