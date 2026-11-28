package no.nav.su.se.bakover.domain.brev.command

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dokument.domain.Brevtype
import dokument.domain.generer.BrevCommand
import dokument.domain.generer.BrevPersoner
import dokument.domain.generer.Dokumenttype
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.PåminnelseNyStønadsperiodePdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.ddMMyyyy
import no.nav.su.se.bakover.common.domain.tid.endOfMonth
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.jobcontext.SendPåminnelseNyStønadsperiodeContext.KunneIkkeSendePåminnelse
import person.domain.Person
import java.time.LocalDate

/**
 * Viktig informasjonsbrev
 */
data class PåminnelseNyStønadsperiodeDokumentCommand(
    override val fødselsnummer: Fnr,
    override val saksnummer: Saksnummer,
    override val sakstype: Sakstype,
    val utløpsdato: LocalDate,
    // Er en bruker med uføre som fyller 67 år i stønadsperiode sin siste måned
    val uføreSomFyller67: Boolean,
) : BrevCommand {
    override val saksbehandler: NavIdentBruker? get() = null
    override val attestant: NavIdentBruker? get() = null
    override val dokumenttype: Dokumenttype = Dokumenttype.INFORMASJON_VIKTIG
    override val brevtype: Brevtype = Brevtype.PÅMINNELSE_NY_STØNADSPERIODE

    override fun lagInnhold(brevPersoner: BrevPersoner): PdfInnhold = PåminnelseNyStønadsperiodePdfInnhold(
        sakstype = sakstype,
        personalia = brevPersoner.personalia,
        utløpsdato = utløpsdato.ddMMyyyy(),
        uføreSomFyller67 = uføreSomFyller67,
    )

    companion object {
        fun ny(sak: Sak, person: Person, utløpsdato: LocalDate): Either<KunneIkkeSendePåminnelse, PåminnelseNyStønadsperiodeDokumentCommand> {
            val uføreSomFyller67 = when (sak.type) {
                Sakstype.ALDER -> false
                Sakstype.UFØRE -> {
                    person.er67EllerEldre(utløpsdato.endOfMonth())
                        ?: return KunneIkkeSendePåminnelse.PersonManglerFødselsdato.left()
                }
            }
            return PåminnelseNyStønadsperiodeDokumentCommand(
                fødselsnummer = sak.fnr,
                saksnummer = sak.saksnummer,
                sakstype = sak.type,
                utløpsdato = utløpsdato,
                uføreSomFyller67 = uføreSomFyller67,
            ).right()
        }
    }
}
