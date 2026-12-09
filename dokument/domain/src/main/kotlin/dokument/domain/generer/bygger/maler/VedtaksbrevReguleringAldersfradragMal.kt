package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.BrevDato
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype

data class VedtakVedReguleringPdfInnhold(
    val sakstype: Sakstype,
    val fraOgMed: BrevDato,
    val alderEndretFraOgMed: String,
    val personalia: PersonaliaPdfInnhold,
    val saksbehandlerNavn: String,
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val satsoversikt: SatsoversiktBrev,
    val attestantNavn: String,
) : PdfInnhold {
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
        paragraph("test")
    }
}
