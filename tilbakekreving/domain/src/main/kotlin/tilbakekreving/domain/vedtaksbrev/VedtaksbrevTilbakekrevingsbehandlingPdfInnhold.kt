package tilbakekreving.domain.vedtaksbrev

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold

fun VedtaksbrevTilbakekrevingsbehandlingDokumentCommand.fromBrevCommand(
    personalia: PersonaliaPdfInnhold,
    saksbehandlerNavn: String,
    attestantNavn: String?,
): VedtaksbrevTilbakekrevingsbehandlingPdfInnhold {
    return VedtaksbrevTilbakekrevingsbehandlingPdfInnhold(
        sakstype = sakstype,
        personalia = personalia,
        saksbehandlerNavn = saksbehandlerNavn,
        attestantNavn = attestantNavn,
        fritekst = fritekst,
        månedsoversiktMedSum = vurderingerMedKrav.månedsoversiktMedSum(),
        skalTilbakekreve = skalTilbakekreve,
        dødsbo = dødsbo,
        bruttoSkalIkkeTilbakekreveSummert = vurderingerMedKrav.bruttoSkalIkkeTilbakekreveSummert,
    )
}
