package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.beregning
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fritekst
import no.nav.su.se.bakover.common.domain.sak.Sakstype

data class RevurderingInnvilgelsePdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    override val attestantNavn: String,
    val sakstype: Sakstype,
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val fritekst: String?,
    val harEktefelle: Boolean,
    val forventetInntektStørreEnn0: Boolean,
    val satsoversikt: SatsoversiktBrev,
) : PdfInnhold.Brev.MedSaksbehandlerOgAttestant {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = revurderingInnvilgelse(this)

    companion object {
        const val TITTEL = "Vi har vurdert den supplerende stønaden din på nytt"
    }
}

val revurderingInnvilgelse = { pdfInnhold: RevurderingInnvilgelsePdfInnhold ->
    vedtaksbrev(
        tittel = pdfInnhold.tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
    ) {
        pdfInnhold.fritekst?.let { fritekst(it) }
        beregning(
            sakstype = pdfInnhold.sakstype,
            satsoversikt = pdfInnhold.satsoversikt,
            forventetInntektStørreEnn0 = pdfInnhold.forventetInntektStørreEnn0,
            beregningsperioder = pdfInnhold.beregningsperioder,
        )
        fellesKlageinfo(pdfInnhold.sakstype)
    }
}
