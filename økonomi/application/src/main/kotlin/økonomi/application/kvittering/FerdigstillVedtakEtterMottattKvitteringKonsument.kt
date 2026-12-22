package økonomi.application.kvittering

import arrow.core.Either
import arrow.core.getOrElse
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørKvittering
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.hendelse.domain.HendelseId
import no.nav.su.se.bakover.hendelse.domain.HendelsekonsumenterRepo
import no.nav.su.se.bakover.hendelse.domain.Hendelseskonsument
import no.nav.su.se.bakover.hendelse.domain.HendelseskonsumentId
import no.nav.su.se.bakover.vedtak.application.FerdigstillVedtakService
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import økonomi.domain.kvittering.UtbetalingskvitteringRepo
import økonomi.domain.utbetaling.Utbetaling

/**
 * Tidligere steg:
 * 1. Mottar en kvittering for en utbetaling fra oppdrag - lagrer en hendelse som ikke er knyttet til sak.
 * 2. Knytter kvitteringen til en sak og utbetaling.
 * Dette steget:
 * 3. Ferdigstiller vedtaket, dersom det ikke allerede er ferdigstilt. Dette gjelder bare noen vedtakstyper.
 */
class FerdigstillVedtakEtterMottattKvitteringKonsument(
    private val ferdigstillVedtakService: FerdigstillVedtakService,
    private val utbetalingKvitteringRepo: UtbetalingskvitteringRepo,
    private val sakService: SakService,
    private val sessionFactory: SessionFactory,
    private val hendelsekonsumenterRepo: HendelsekonsumenterRepo,
    private val historiskOpphør: HistoriskOpphørKvittering,
) : Hendelseskonsument {

    private val log: Logger = LoggerFactory.getLogger(this::class.java)

    override val konsumentId = HendelseskonsumentId("FerdigstillVedtakEtterMottattKvittering")

    fun ferdigstillVedtakEtterMottattKvittering() {
        Either.catch {
            utbetalingKvitteringRepo.hentUprosesserteKnyttetUtbetalingskvitteringTilSak(
                konsumentId = konsumentId,
            ).forEach { hendelseId ->
                prosesserEnHendelse(hendelseId)
            }
        }.onLeft {
            log.error("Feil under kjøring av hendelseskonsument $konsumentId", it)
        }
    }

    private fun prosesserEnHendelse(hendelseId: HendelseId) {
        val hendelse = utbetalingKvitteringRepo.hentKnyttetUtbetalingskvitteringTilSakHendelse(hendelseId)
            ?: throw IllegalStateException("Fant ikke kvittering for hendelseId $hendelseId")

        val sak = sakService.hentSak(hendelse.sakId).getOrElse {
            throw IllegalStateException("Fant ikke sak for sakId $hendelse.sakId")
        }
        val utbetaling = sak.utbetalinger.filter { it.id == hendelse.utbetalingId }.let {
            if (it.isEmpty()) null else it.single()
        }
        val opphørskvittering = if (utbetaling == null && historiskOpphør.finnesOpphørsmelding(sak.id, hendelse.utbetalingId)) {
            utbetalingKvitteringRepo.hentUtbetalingskvitteringerPåSakHendelser(sak.id)
                .filter { it.utbetalingId == hendelse.utbetalingId }
                .maxBy { it.versjon }
                .kvittering
        } else {
            null
        }
        if (opphørskvittering == null && utbetaling !is Utbetaling.OversendtUtbetaling.MedKvittering) {
            throw IllegalStateException("Fant ikke kvittert utbetaling ${hendelse.utbetalingId} på sak ${sak.id}")
        }
        sessionFactory.withTransactionContext { tx ->
            // Denne lagrer dokumentet for videre prosessering og prøver lukke oppgave etterpå (får ikke feilmelding dersom sistnevnte feiler)
            val resultat = if (opphørskvittering != null) {
                if (!opphørskvittering.erKvittertOk()) {
                    log.error("Oppdrag avviste historisk opphør ${hendelse.utbetalingId} på sak ${sak.id}")
                }
                historiskOpphør.ferdigstillOpphør(sak.info(), hendelse.utbetalingId, opphørskvittering, tx)
            } else {
                check(utbetaling is Utbetaling.OversendtUtbetaling.MedKvittering)
                ferdigstillVedtakService.ferdigstillVedtakEtterUtbetaling(utbetaling, tx)
            }
            resultat
                .onLeft {
                    log.error("Feil under ferdigstilling av vedtak etter mottatt kvittering for sak ${sak.saksnummer}, utbetaling ${hendelse.utbetalingId} og hendelse $hendelseId. Underliggende feil: $it")
                }.onRight {
                    hendelsekonsumenterRepo.lagre(
                        hendelseId = hendelseId,
                        konsumentId = konsumentId,
                        context = tx,
                    )
                }
        }
    }
}
