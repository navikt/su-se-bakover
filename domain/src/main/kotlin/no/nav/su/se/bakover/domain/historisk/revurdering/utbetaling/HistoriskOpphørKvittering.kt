package no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling

import arrow.core.Either
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtakMedUtbetaling
import økonomi.domain.kvittering.Kvittering
import java.util.UUID

interface HistoriskOpphørKvittering {
    fun finnesOpphørsmelding(sakId: UUID, utbetalingId: UUID30): Boolean

    fun ferdigstillOpphør(
        sakInfo: SakInfo,
        utbetalingId: UUID30,
        kvittering: Kvittering,
        transaksjon: TransactionContext,
    ): Either<KunneIkkeFerdigstilleVedtakMedUtbetaling, Unit>
}
