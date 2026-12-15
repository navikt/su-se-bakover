package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningBrev
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.dagOgMåned
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

data class VedtakVedReguleringPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    override val attestantNavn: String,
    val sakstype: Sakstype,
    val fraOgMed: LocalDate,
    // val alderEndretFraOgMed: LocalDate,
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val satsoversikt: SatsoversiktBrev,
) : PdfInnhold.Brev.MedSaksbehandlerOgAttestant {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = vedtaksbrevReguleringAldersfradrag(this)

    companion object {
        const val TITTEL = "Vedtak for regulering etter endret alderspensjon"
    }
}

val vedtaksbrevReguleringAldersfradrag = { pdfInnhold: VedtakVedReguleringPdfInnhold ->
    vedtaksbrev(
        tittel = "Den supplerende stønaden din er endret",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        val alderEndretFraOgMed: LocalDate = pdfInnhold.fraOgMed.minusMonths(1)
        paragraph("Alderspensjonen din økte fra ${alderEndretFraOgMed.dagOgMåned()} fordi du har fått økt alderspensjon grunnet ny opptjening.")
        paragraph("Den supplerende stønaden din er derfor omregnet fra ${pdfInnhold.fraOgMed.dagOgMåned()}, måneden etter at alderspensjonen din økte.")
        paragraph("Etter forvaltningsloven § 16 skal en part som ikke allerede har uttalt seg i saken, enten ved søknad eller på annen måte, varsles om revurdering i forkant av vedtak. Varsling kan unnlates hvis det anses åpenbart unødvendig. Fordi vurderingen vår ikke vil kunne endres på bakgrunn av eventuelle tilbakemeldinger fra deg, er varsling unnlatt.")
        title2("Begrunnelse")
        paragraph("Hvis inntekten din endrer seg i stønadsperioden, skal den supplerende stønaden din endres hvis inntektsendringen gjør at du får minst 10 prosent endring i utbetalt supplerende stønad.")
        paragraph("Hvis inntekten øker, skal den supplerende stønaden omregnes fra måneden etter at inntekten økte. Stønaden skal omregnes fra samme måned som inntektsendringen hvis inntekten din blir redusert.")
        paragraph("Økningen i alderspensjonen din medfører minst 10 prosent endring i utbetalt supplerende stønad.")
        paragraph("Den supplerende stønaden din er derfor endret fra ${pdfInnhold.fraOgMed.dagOgMåned()}.")
        paragraph("Vedtaket er gjort etter lov om supplerende stønad til personer med kort botid i Norge §§ 6, 10 og 11 tredje ledd.")
    }
}
