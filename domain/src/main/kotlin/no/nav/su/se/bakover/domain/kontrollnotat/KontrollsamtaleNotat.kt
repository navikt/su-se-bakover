package no.nav.su.se.bakover.domain.kontrollnotat

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.common.tid.Tidspunkt
import java.time.LocalDate
import java.util.UUID

data class KontrollsamtaleNotat(
    val id: UUID,
    val sakId: UUID,
    val opprettet: Tidspunkt,
    val personligOppmøte: Boolean,
    val fullmaktOgLegeerklæring: Boolean?,
    val originalPass: Boolean,
    val gyldigPass: Boolean,
    val harVærtUtenlands: Boolean,
    val utenlandsoppholdDatoer: List<KontrollsamtaleReiseDato>,
    val harPlanerOmUtenlandsreise: Boolean,
    val planlagteUtenlandsreiseDatoer: List<KontrollsamtaleReiseDato>,
    val reiseDokumentasjon: Boolean,
    val økonomiskSituasjon: Boolean,
    val andreForhold: Boolean,
    val skatteOpplysninger: Boolean,
    val fritekst: String?,
    val journalpostId: JournalpostId? = null,

)

data class KontrollsamtaleReiseDato(
    val utreiseDato: LocalDate,
    val innreiseDato: LocalDate,
) {
    companion object {
        fun create(
            utreiseDato: LocalDate,
            innreiseDato: LocalDate,
        ): Either<KontrollsamtaleReiseDatoFeilRekkefølge, KontrollsamtaleReiseDato> {
            if (utreiseDato >= innreiseDato) {
                return KontrollsamtaleReiseDatoFeilRekkefølge.left()
            }
            return KontrollsamtaleReiseDato(utreiseDato, innreiseDato).right()
        }
    }
}

object KontrollsamtaleReiseDatoFeilRekkefølge
