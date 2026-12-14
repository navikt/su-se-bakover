package dokument.domain.generer.bygger.maler.brev

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.LagPdfBestilling.vedtaksbrev
import dokument.domain.generer.bygger.fellesKlageinfo
import dokument.domain.generer.bygger.fritekst
import no.nav.su.se.bakover.common.domain.sak.Sakstype

data class KlageAvvistPdfInnhold(
    override val personalia: PersonaliaPdfInnhold,
    override val saksbehandlerNavn: String,
    override val attestantNavn: String,
    val sakstype: Sakstype,
    val saksnummer: Long,
    val fritekst: String,
    val dødsbo: Boolean,
) : PdfInnhold.Brev.MedSaksbehandlerOgAttestant {
    override val tittel = TITTEL

    override fun lagPdfBestilling() = avvistKlage(this)

    companion object {
        const val TITTEL = "Avvist klage"
    }
}

val avvistKlage = { pdfInnhold: KlageAvvistPdfInnhold ->
    val tittel = if (pdfInnhold.dødsbo) {
        "Nav har avvist dødsboets klage"
    } else {
        "Nav har avvist klagen din"
    }
    vedtaksbrev(
        tittel = tittel,
        personalia = pdfInnhold.personalia,
        saksbehandler = pdfInnhold.saksbehandlerNavn,
        attestant = pdfInnhold.attestantNavn,
        dødsbo = pdfInnhold.dødsbo,
    ) {
        fritekst(pdfInnhold.fritekst)
        fellesKlageinfo(pdfInnhold.sakstype, dødsbo = pdfInnhold.dødsbo)
    }
}
