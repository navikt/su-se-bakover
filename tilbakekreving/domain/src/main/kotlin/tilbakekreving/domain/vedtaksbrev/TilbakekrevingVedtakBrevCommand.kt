package tilbakekreving.domain.vedtaksbrev

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.EnkeltMånedsoversikt
import dokument.domain.generer.bygger.maler.brev.MånedsoversiktMedSum
import dokument.domain.generer.bygger.maler.brev.TilbakekrevingVedtakPdfInnhold
import dokument.domain.generer.bygger.maler.brev.Vurdering
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.hendelse.domain.SakshendelseCommand
import tilbakekreving.domain.vurdering.PeriodevurderingMedKrav
import tilbakekreving.domain.vurdering.VurderingerMedKrav
import java.util.UUID

/**
 * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [TilbakekrevingVedtakPdfInnhold]
 */
data class TilbakekrevingVedtakBrevCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val correlationId: CorrelationId?,
    override val sakId: UUID,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    override val attestant: NavIdentBruker.Attestant?,
    val fritekst: String?,
    val vurderingerMedKrav: VurderingerMedKrav,
    val skalTilbakekreve: Boolean,
    val dødsbo: Boolean,
) : BrevCommand.MedSaksbehandlerOgAttestant,
    SakshendelseCommand {
    override val utførtAv: NavIdentBruker = saksbehandler
    override val brukerroller: List<Brukerrolle> = emptyList()

    override fun lagInnholdOgPdfBestilling(
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String,
        attestant: String,
    ): DokumentTittelOgPdfBestilling {
        val innhold = TilbakekrevingVedtakPdfInnhold(
            sakstype = sakstype,
            personalia = personalia,
            saksbehandlerNavn = saksbehandler,
            attestantNavn = attestant,
            fritekst = fritekst,
            månedsoversiktMedSum = vurderingerMedKrav.månedsoversiktMedSum(),
            skalTilbakekreve = skalTilbakekreve,
            dødsbo = dødsbo,
            bruttoSkalIkkeTilbakekreveSummert = vurderingerMedKrav.bruttoSkalIkkeTilbakekreveSummert,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}

fun VurderingerMedKrav.månedsoversiktMedSum(): MånedsoversiktMedSum {
    return MånedsoversiktMedSum(
        sorterteMåneder = this.perioder.map {
            EnkeltMånedsoversikt(
                periode = it.periode,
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
