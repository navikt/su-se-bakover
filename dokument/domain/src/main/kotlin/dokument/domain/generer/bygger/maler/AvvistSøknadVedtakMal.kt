package dokument.domain.generer.bygger.maler

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.informasjonsbrev
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fritekst
import dokument.domain.generer.bygger.fødselsnummerAvsnitt
import dokument.domain.generer.bygger.postadresse
import no.nav.su.se.bakover.common.domain.sak.Sakstype

// Avvisning etter søknad for tidlig. Skjer hovedsaklig når bruker har en løpende ytelse som nærmer seg slutt.
// Men mal og innhold er kun fritekst så kan benyttes til generelle avvisninger.
data class AvvistSøknadVedtakPdfInnhold(
    val sakstype: Sakstype,
    val personalia: PersonaliaPdfInnhold,
    val saksbehandlerNavn: String,
    val fritekst: String?,
) : PdfInnhold {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = avvistSøknadVedtak(this)

    companion object {
        const val TITTEL = "Søknaden din om supplerende stønad er avvist"
    }
}

val avvistSøknadVedtak = { pdfInnhold: AvvistSøknadVedtakPdfInnhold ->
    // Dette er i praksis et vedtaksbrev men siden det hovedsaklig bruker til avvisning pga for tidlig søknad og
    // ikke avlsag etter vurdering av vilkår er det ingen attestant.
    // Passer derfor bedre med informasjonsbrev
    informasjonsbrev(
        tittel = "Vi har avslått søknaden din om supplerende stønad",
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        vedlegg = emptyList(),
    ) {
        fødselsnummerAvsnitt(pdfInnhold.personalia)
        pdfInnhold.fritekst?.let { fritekst(it) }
        fellesKlageinfo(pdfInnhold.sakstype)
        postadresse()
    }
}
