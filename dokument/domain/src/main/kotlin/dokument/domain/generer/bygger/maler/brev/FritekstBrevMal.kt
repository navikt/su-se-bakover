package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.harDuSpørsmål
import dokument.domain.generer.bygger.riktekst
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.su.se.bakover.common.domain.sak.Sakstype

data class FritekstPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    val sakstype: Sakstype,
    override val tittel: String,
    val fritekst: String,
) : PdfInnhold.Brev.MedSaksbehandler {
    override fun lagPdfBestilling() = fritekstDokument(this)
}

val fritekstDokument = { pdfInnhold: FritekstPdfInnhold ->
    informasjonsbrev(
        tittel = pdfInnhold.tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
    ) {
        paragraph("Fødselsnummer: ${pdfInnhold.personalia.fødselsnummer}")
        riktekst(pdfInnhold.fritekst)
        harDuSpørsmål(pdfInnhold.sakstype)
    }
}
