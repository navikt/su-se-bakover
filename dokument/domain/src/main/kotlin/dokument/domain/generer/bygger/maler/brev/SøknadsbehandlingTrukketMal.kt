package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.dagOgMåned
import dokument.domain.generer.bygger.harDuSpørsmål
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

data class SøknadsbehandlingTrukketPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    val søknadMottatt: LocalDate,
    val trukketDato: LocalDate,
    val sakstype: Sakstype,
) : PdfInnhold.Brev.MedSaksbehandler {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = søknadTrukket(this)

    companion object {
        const val TITTEL = "Bekrefter at søknad er trukket"
    }
}

val søknadTrukket = { pdfInnhold: SøknadsbehandlingTrukketPdfInnhold ->
    informasjonsbrev(
        tittel = "Søknaden din om supplerende stønad er trukket",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
    ) {
        paragraph(
            "Nav viser til søknaden din om supplerende stønad mottatt ${pdfInnhold.søknadMottatt.dagOgMåned()}. " +
                "Du har i henvendelse av ${pdfInnhold.trukketDato.dagOgMåned()} opplyst at du ønsker å trekke søknaden.",
        )
        paragraph(
            "Vi vil med dette bekrefte at søknaden om supplerende stønad er trukket, og ikke vil bli ytterligere behandlet.",
        )
        paragraph("Du må levere ny søknad hvis du på et senere tidspunkt likevel ønsker å søke supplerende stønad.")
        paragraph(
            "Supplerende stønad kan innvilges inntil 3 måneder forut for søknadstidspunktet hvis vilkårene var oppfylt i " +
                "hele denne perioden. Ved en ny søknad blir den nye søknaden utgangspunktet for det tidspunktet du kan " +
                "innvilges supplerende stønad fra.",
        )
        paragraph("Vi gjør oppmerksom på at du etter forvaltningsloven § 18 har rett til å se sakens dokumenter.")
        harDuSpørsmål(pdfInnhold.sakstype)
    }
}
