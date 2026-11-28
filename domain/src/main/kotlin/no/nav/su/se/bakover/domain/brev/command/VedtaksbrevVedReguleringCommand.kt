package no.nav.su.se.bakover.domain.brev.command

import beregning.domain.Beregning
import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.VedtakVedReguleringPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyyFormatter
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.brev.Satsoversikt
import no.nav.su.se.bakover.domain.brev.beregning.LagBrevinnholdForBeregning
import no.nav.su.se.bakover.domain.brev.toBrev
import java.time.LocalDate

data class VedtaksbrevVedReguleringCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    val fraOgMed: LocalDate,
    override val saksbehandler: NavIdentBruker,
    override val attestant: NavIdentBruker.Attestant?,
    val beregning: Beregning,
    val satsoversikt: Satsoversikt,
) : BrevCommand {
    override val dokumenttype: Dokumenttype = Dokumenttype.VEDTAK
    override val brevtype: Brevtype = Brevtype.VEDTAK

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = VedtakVedReguleringPdfInnhold(
        sakstype = sakstype,
        fraOgMed = fraOgMed.format(ddMMyyyyFormatter),
        alderEndretFraOgMed = fraOgMed.minusMonths(1).formatMonthYear(),
        personalia = brevPersoner.personalia,
        saksbehandlerNavn = brevPersoner.saksbehandlerNavn,
        beregningsperioder = LagBrevinnholdForBeregning(beregning).brevInnhold,
        satsoversikt = satsoversikt.toBrev(),
        attestantNavn = brevPersoner.attestantNavn,
    )
}
