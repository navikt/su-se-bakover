package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.fødselsnummerAvsnitt
import dokument.domain.generer.bygger.postadresse
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype

/**
 * Brev for når en revurdering er forhåndsvarslet
 * hvis revurderingen ikke er forhåndsvarslet, er det ikke noe brev.
 */
data class AvsluttRevurderingPdfInnhold(
    val sakstype: Sakstype,
    val personalia: PersonaliaPdfInnhold,
    val saksbehandlerNavn: String,
    val fritekst: String?,
) : PdfInnhold {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = avsluttRevurdering(this)

    companion object {
        const val TITTEL = "Ikke grunnlag for revurdering"
    }
}

val avsluttRevurdering = { pdfInnhold: AvsluttRevurderingPdfInnhold ->
    informasjonsbrev(
        tittel = "Varsel om at ny vurdering av din supplerende stønad er blitt avsluttet",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        vedlegg = emptyList(),
    ) {
        fødselsnummerAvsnitt(pdfInnhold.personalia)
        paragraph(
            "Vi har ikke funnet grunnlag for å revurdere din supplerende stønad, din supplerende stønad vil derfor ikke " +
                "bli endret.",
        )
        pdfInnhold.fritekst?.takeIf { it.isNotBlank() }?.let { fritekst(it) }
        postadresse()
    }
}
