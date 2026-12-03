package tilbakekreving.domain.vedtaksbrev

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import no.nav.su.se.bakover.common.domain.tid.toBrevformat
import java.time.Clock
import java.time.LocalDate

fun VedtaksbrevTilbakekrevingsbehandlingDokumentCommand.fromBrevCommand(
    personalia: PersonaliaPdfInnhold,
    saksbehandlerNavn: String,
    attestantNavn: String?,
    clock: Clock,
): VedtaksbrevTilbakekrevingsbehandlingPdfInnhold {
    return VedtaksbrevTilbakekrevingsbehandlingPdfInnhold(
        sakstype = sakstype,
        personalia = personalia,
        saksbehandlerNavn = saksbehandlerNavn,
        attestantNavn = attestantNavn,
        fritekst = fritekst,
        // TODO PdfBygger ryddejobb - dataklasse kan ha typet dato. Formatering skal skje i mal.
        dato = LocalDate.now(clock).toBrevformat(),
        månedsoversiktMedSum = vurderingerMedKrav.månedsoversiktMedSum(),
        skalTilbakekreve = skalTilbakekreve,
        dødsbo = dødsbo,
        bruttoSkalIkkeTilbakekreveSummert = vurderingerMedKrav.bruttoSkalIkkeTilbakekreveSummert,
    )
}
