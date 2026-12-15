package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

data class VedtakVedReguleringPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    override val attestantNavn: String,
    val sakstype: Sakstype,
    val fraOgMed: LocalDate,
    val alderEndretFraOgMed: LocalDate,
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
        tittel = "Vi har vurdert din supplerende stønad på nytt",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        paragraph("Denne malen er ikke implementert enda")
    }
}
