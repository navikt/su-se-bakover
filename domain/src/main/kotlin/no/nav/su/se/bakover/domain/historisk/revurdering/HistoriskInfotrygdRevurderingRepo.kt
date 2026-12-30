package no.nav.su.se.bakover.domain.historisk.revurdering

import arrow.core.Either
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Periode
import økonomi.domain.utbetaling.Utbetalinger
import java.util.UUID

interface HistoriskInfotrygdRevurderingRepo {
    fun opprett(
        revurdering: HistoriskInfotrygdRevurdering,
        projeksjonFullført: Tidspunkt,
    ): Either<KunneIkkeOppretteHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering>

    fun lagre(
        revurdering: HistoriskInfotrygdRevurdering,
        transactionContext: TransactionContext = defaultTransactionContext(),
    )

    fun hent(id: HistoriskInfotrygdRevurderingId): HistoriskInfotrygdRevurdering?

    fun låsSakForIverksettelse(sakId: UUID, transaksjon: TransactionContext)

    fun lagreIverksettelse(
        iverksatt: HistoriskInfotrygdRevurdering,
        forventetStatus: HistoriskInfotrygdRevurderingStatus,
        forventetOppdatert: Tidspunkt,
        transaksjon: TransactionContext,
    ): Boolean

    fun finnesUtbetalingForSak(sakId: UUID, transaksjon: TransactionContext): Boolean

    fun finnesOpphørsmeldingForSak(sakId: UUID, transaksjon: TransactionContext? = null): Boolean

    /** Returnerer null bare når saken ikke har et iverksatt rent opphør. */
    fun hentSisteOpphørslinjeMedOkKvittering(sakId: UUID): Either<Utbetalinger.Kvitteringsfeil, UUID30?>

    fun finnesOpphørsmelding(sakId: UUID, utbetalingId: UUID30): Boolean

    fun hentLåstForUtbetaling(utbetalingId: UUID30, transaksjon: TransactionContext): HistoriskInfotrygdRevurdering?

    fun finnesVedtaksbrev(id: HistoriskInfotrygdRevurderingId, transaksjon: TransactionContext): Boolean

    fun hentForSak(sakId: UUID): List<HistoriskInfotrygdRevurderingOversiktsrad>

    fun hentVedtaksoppsummering(id: HistoriskInfotrygdRevurderingsvedtakId): HistoriskInfotrygdVedtaksoppsummering?

    fun lagreVedtak(
        vedtak: HistoriskInfotrygdRevurderingsvedtak,
        transactionContext: TransactionContext = defaultTransactionContext(),
    )

    fun finnesVedtakForRevurdering(
        id: HistoriskInfotrygdRevurderingId,
        transaksjon: TransactionContext? = null,
    ): Boolean

    fun hentIverksatteMånedsresultater(
        sakId: UUID,
        periode: Periode,
        transaksjon: TransactionContext? = null,
    ): List<IverksatteMånedsresultater>

    fun defaultTransactionContext(): TransactionContext
}
