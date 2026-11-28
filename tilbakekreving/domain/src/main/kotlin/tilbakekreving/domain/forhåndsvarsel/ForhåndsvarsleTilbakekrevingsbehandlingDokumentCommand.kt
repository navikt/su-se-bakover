package tilbakekreving.domain.forhåndsvarsel

import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.BeregningFeilutbetaltBeløp
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.KravgrunnlagBrev
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.toBrevformat
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.hendelse.domain.SakshendelseCommand
import tilbakekreving.domain.kravgrunnlag.Kravgrunnlag
import java.time.LocalDate
import java.util.UUID

data class ForhåndsvarsleTilbakekrevingsbehandlingDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val correlationId: CorrelationId?,
    override val sakId: UUID,
    override val sakstype: Sakstype,
    override val saksbehandler: NavIdentBruker.Saksbehandler,
    val fritekst: String?,
    val kravgrunnlag: Kravgrunnlag?,
    val dødsbo: Boolean,
) : BrevCommand,
    SakshendelseCommand {
    override val attestant: NavIdentBruker? get() = null
    override val dokumenttype: Dokumenttype = Dokumenttype.INFORMASJON_VIKTIG
    override val brevtype: Brevtype = Brevtype.FORHANDSVARSEL

    override val utførtAv: NavIdentBruker? = null
    override val brukerroller: List<Brukerrolle> = emptyList()

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold {
        if (dødsbo) {
            kravgrunnlag?.periode
                ?: throw IllegalStateException("Kan ikke forhåndsvarsle tilbakekreving dødsbo uten kravgrunnlag.")
        }
        return ForhåndsvarselTilbakekrevingPdfInnhold(
            personalia = brevPersoner.personalia,
            saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
            fritekst = fritekst,
            dato = LocalDate.now().toBrevformat(),
            kravgrunnlag = kravgrunnlag?.toBrev(),
            sakstype = sakstype,
            dødsbo = dødsbo,
            // TODO kan fjernes med su-pdfgen
            fraOgMed = kravgrunnlag?.periode?.fraOgMed?.toString(),
            tilOgMed = kravgrunnlag?.periode?.tilOgMed?.toString(),
        )
    }
}

private fun Kravgrunnlag.toBrev() = KravgrunnlagBrev(
    sumBruttoSkalTilbakekreve = summertBruttoFeilutbetaling,
    beregningFeilutbetaltBeløp = grunnlagsperioder.map {
        BeregningFeilutbetaltBeløp(
            periode = it.periode.ddMMyyyy(),
            bruttoSkalTilbakekreve = it.bruttoFeilutbetaling,
        )
    },
    periode = periode,
)
