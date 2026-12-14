package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.harDuSpørsmål
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype

/**
 * Dersom man avslutter en forhåndsvarslet revurdering,
 * så sender vi et brev som informerer om at de kan se bort fra forhåndsvarselet.
 */
data class RevurderingAvsluttPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    val sakstype: Sakstype,
    val fritekst: String?,
) : PdfInnhold.Brev.MedSaksbehandler {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = avsluttRevurdering(this)

    companion object {
        const val TITTEL = "Ikke grunnlag for revurdering"
    }
}

val avsluttRevurdering = { pdfInnhold: RevurderingAvsluttPdfInnhold ->
    informasjonsbrev(
        tittel = "Varsel om at ny vurdering av din supplerende stønad er blitt avsluttet",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
    ) {
        paragraph(
            "Vi har ikke funnet grunnlag for å revurdere din supplerende stønad, din supplerende stønad vil derfor ikke " +
                "bli endret.",
        )
        pdfInnhold.fritekst?.takeIf { it.isNotBlank() }?.let { fritekst(it) }
        harDuSpørsmål(pdfInnhold.sakstype)
    }
}
