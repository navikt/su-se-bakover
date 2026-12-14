package tilbakekreving.domain.forhåndsvarsel

import dokument.domain.BrevCommand
import dokument.domain.DokumentTittelOgPdfBestilling
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.BeregningFeilutbetaltBeløp
import dokument.domain.generer.bygger.maler.brev.KravgrunnlagBrev
import dokument.domain.generer.bygger.maler.brev.TilbakekrevingForhåndsvarselPdfInnhold
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.hendelse.domain.SakshendelseCommand
import tilbakekreving.domain.kravgrunnlag.Kravgrunnlag
import java.util.UUID
import javax.jms.IllegalStateException

/**
 * Produserer [dokument.domain.generer.bygger.PdfBestilling] med [TilbakekrevingForhåndsvarselPdfInnhold]
 */
data class TilbakekrevingForhåndsvarselBrevCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val correlationId: CorrelationId?,
    override val sakId: UUID,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val fritekst: String?,
    val kravgrunnlag: Kravgrunnlag?,
    val dødsbo: Boolean,
) : BrevCommand.MedSaksbehandler,
    SakshendelseCommand {
    override val utførtAv: NavIdentBruker? = null
    override val brukerroller: List<Brukerrolle> = emptyList()
    override fun lagInnholdOgPdfBestilling(
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String,
    ): DokumentTittelOgPdfBestilling {
        if (dødsbo) {
            kravgrunnlag?.periode
                ?: throw IllegalStateException("Kan ikke forhåndsvarsle tilbakekreving dødsbo uten kravgrunnlag.")
        }
        val innhold = TilbakekrevingForhåndsvarselPdfInnhold(
            personalia = personalia,
            saksbehandlerNavn = saksbehandler,
            fritekst = fritekst,
            kravgrunnlag = kravgrunnlag?.toBrev(),
            sakstype = sakstype,
            dødsbo = dødsbo,
        )
        return DokumentTittelOgPdfBestilling(
            tittel = innhold.tittel,
            pdfBestilling = innhold.lagPdfBestilling(),
        )
    }
}

private fun Kravgrunnlag.toBrev() = KravgrunnlagBrev(
    sumBruttoSkalTilbakekreve = summertBruttoFeilutbetaling,
    beregningFeilutbetaltBeløp = grunnlagsperioder.map {
        BeregningFeilutbetaltBeløp(
            periode = it.periode,
            bruttoSkalTilbakekreve = it.bruttoFeilutbetaling,
        )
    },
    periode = periode,
)
