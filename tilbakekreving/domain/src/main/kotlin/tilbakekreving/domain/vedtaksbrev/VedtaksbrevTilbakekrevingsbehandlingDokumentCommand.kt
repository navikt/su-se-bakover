package tilbakekreving.domain.vedtaksbrev

import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.EnkeltMånedsoversikt
import dokument.domain.generer.bygger.maler.MånedsoversiktMedSum
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.Vurdering
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.toBrevformat
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.hendelse.domain.SakshendelseCommand
import tilbakekreving.domain.vurdering.PeriodevurderingMedKrav
import tilbakekreving.domain.vurdering.VurderingerMedKrav
import java.time.LocalDate
import java.util.UUID

/**
 * @property attestant er null når saksbehandler skal forhåndsvise brevet.
 */
data class VedtaksbrevTilbakekrevingsbehandlingDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val correlationId: CorrelationId?,
    override val sakId: UUID,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker,
    override val attestant: NavIdentBruker?,
    val fritekst: String?,
    val vurderingerMedKrav: VurderingerMedKrav,
    val skalTilbakekreve: Boolean,
    val dødsbo: Boolean,
) : BrevCommand,
    SakshendelseCommand {
    override val dokumenttype: Dokumenttype = Dokumenttype.VEDTAK
    override val brevtype: Brevtype = Brevtype.VEDTAK
    override val utførtAv: NavIdentBruker = saksbehandler
    override val brukerroller: List<Brukerrolle> = emptyList()

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = VedtaksbrevTilbakekrevingsbehandlingPdfInnhold(
        sakstype = sakstype,
        personalia = brevPersoner.personalia,
        saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
        attestantNavn = brevPersoner.attestantNavn,
        fritekst = fritekst,
        // Denne formateres annerledes enn i personalia, selvom begge deler er dagens dato. 2021-01-01 vil gi 01.01.2021 i personalia, mens 1. januar 2021 i dette feltet.
        // TODO jah: Kanskje vi kan bruke denne i su-pdfgen? https://github.com/navikt/pdfgen/blob/master/src/main/kotlin/no/nav/pdfgen/template/Helpers.kt
        dato = LocalDate.now().toBrevformat(),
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
