package tilbakekreving.domain.vedtaksbrev

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.EnkeltMånedsoversikt
import dokument.domain.generer.bygger.maler.MånedsoversiktMedSum
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.Vurdering
import no.nav.su.se.bakover.common.domain.tid.toBrevformat
import tilbakekreving.domain.vurdering.PeriodevurderingMedKrav
import tilbakekreving.domain.vurdering.VurderingerMedKrav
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

fun VurderingerMedKrav.månedsoversiktMedSum(): MånedsoversiktMedSum {
    return MånedsoversiktMedSum(
        sorterteMåneder = this.perioder.map {
            EnkeltMånedsoversikt(
                periode = it.periode.ddMMyyyy(),
                vurdering = when (it) {
                    is PeriodevurderingMedKrav.SkalIkkeTilbakekreve -> Vurdering.SkalIkkeTilbakekreve
                    is PeriodevurderingMedKrav.SkalTilbakekreve -> Vurdering.SkalTilbakekreve
                },
                bruttoSkalTilbakekreve = it.bruttoSkalTilbakekreve,
                nettoSkalTilbakekreve = it.nettoSkalTilbakekreve,
            )
        },
        sumBruttoSkalTilbakekreve = this.bruttoSkalTilbakekreveSummert,
        sumNettoSkalTilbakekreve = this.nettoSkalTilbakekreveSummert,
    )
}
