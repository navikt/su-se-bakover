package dokument.domain.generer.bygger.maler

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.harDuSpørsmål
import dokument.domain.generer.bygger.postadresse
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype

@JsonPropertyOrder(
    "personalia",
    "saksbehandlerNavn",
    "tittel",
    "fritekst",
    "sakstype",
)
data class FritekstPdfInnhold(
    val sakstype: Sakstype,
    val personalia: PersonaliaPdfInnhold,
    val saksbehandlerNavn: String,
    override val tittel: String,
    val fritekst: String,
) : PdfInnhold {
    override fun lagPdfBestilling() = fritekstDokument(this)
}

val fritekstDokument = { pdfInnhold: FritekstPdfInnhold ->
    informasjonsbrev(
        tittel = pdfInnhold.tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        vedlegg = emptyList(),
    ) {
        paragraph("Fødselsnummer: ${pdfInnhold.personalia.fødselsnummer}")
        fritekst(pdfInnhold.fritekst)
        harDuSpørsmål(pdfInnhold.sakstype)
        postadresse()
    }
}
