package økonomi.application.kvittering

import arrow.core.Either
import arrow.core.Nel
import arrow.core.flatMap
import arrow.core.flattenOrAccumulate
import arrow.core.getOrElse
import arrow.core.nonEmptyListOf
import arrow.core.right
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørKvittering
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.hendelse.domain.DefaultHendelseMetadata
import no.nav.su.se.bakover.hendelse.domain.HendelseId
import no.nav.su.se.bakover.hendelse.domain.HendelsekonsumenterRepo
import no.nav.su.se.bakover.hendelse.domain.Hendelseskonsument
import no.nav.su.se.bakover.hendelse.domain.HendelseskonsumentId
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import økonomi.application.utbetaling.UtbetalingService
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.kvittering.RåUtbetalingskvitteringhendelse
import økonomi.domain.kvittering.UtbetalingskvitteringPåSakHendelse
import økonomi.domain.kvittering.UtbetalingskvitteringRepo
import økonomi.domain.utbetaling.Utbetaling
import java.time.Clock

class KnyttKvitteringTilSakOgUtbetalingKonsument(
    private val utbetalingKvitteringRepo: UtbetalingskvitteringRepo,
    private val sakService: SakService,
    private val hendelsekonsumenterRepo: HendelsekonsumenterRepo,
    private val mapRåXmlTilSaksnummerOgUtbetalingId: (String) -> Triple<Saksnummer, UUID30, Kvittering.Utbetalingsstatus>,
    private val clock: Clock,
    private val sessionFactory: SessionFactory,
    private val utbetalingService: UtbetalingService,
    private val historiskOpphør: HistoriskOpphørKvittering,
) : Hendelseskonsument {

    private val log: Logger = LoggerFactory.getLogger(this::class.java)

    override val konsumentId = HendelseskonsumentId("KnyttKvitteringTilSakOgUtbetaling")

    fun knyttKvitteringerTilSakOgUtbetaling(
        correlationId: CorrelationId,
    ): Either<Nel<Throwable>, Unit> {
        return Either.catch {
            utbetalingKvitteringRepo.hentUprosesserteMottattUtbetalingskvittering(konsumentId = konsumentId)
                .map { hendelseId ->
                    prosesserEnHendelse(hendelseId = hendelseId, correlationId = correlationId)
                }
        }.mapLeft {
            log.error(
                "Kunne ikke prosessere utbetalingskvittering: Det ble kastet en exception ved hentUprosesserteMottattUtbetalingskvittering for konsument $konsumentId",
                it,
            )
            nonEmptyListOf(it)
        }.flatMap {
            it.flattenOrAccumulate().map { }
        }
    }

    /**
     * TODO jah: Bytt fra exception kontrollflyt til lefts. Vil også være enklere og teste.
     */
    private fun prosesserEnHendelse(
        hendelseId: HendelseId,
        correlationId: CorrelationId,
    ): Either<Throwable, Unit> {
        return Either.catch {
            val råKvittering = utbetalingKvitteringRepo.hentRåUtbetalingskvitteringhendelse(hendelseId) ?: run {
                throw IllegalStateException("Kunne ikke prosessere utbetalingskvittering: hentUprosesserteMottattUtbetalingskvittering returnerte hendelseId $hendelseId fra basen, men hentRåUtbetalingskvitteringhendelse fant den ikke. Denne vil prøves på nytt.")
            }
            val (saksnummer, utbetalingId, utbetalingsstatus) = mapRåXmlTilSaksnummerOgUtbetalingId(råKvittering.originalKvittering)

            val sak = sakService.hentSak(saksnummer).getOrElse {
                throw IllegalStateException("Kunne ikke prosessere utbetalingskvittering: Fant ikke saksnummer $saksnummer. Denne vil prøves på nytt.")
            }
            val sakId = sak.id
            val utbetaling = sak.utbetalinger.filter { it.id == utbetalingId }.let {
                if (it.isEmpty()) null else it.single()
            }
            if (utbetaling == null && !historiskOpphør.finnesOpphørsmelding(sakId, utbetalingId)) {
                throw IllegalStateException("Kunne ikke prosessere utbetalingskvittering: Fant ikke melding med id $utbetalingId på sak $saksnummer. Prøver igjen ved neste kjøring.")
            }
            if (
                utbetalingKvitteringRepo.hentUtbetalingskvitteringerPåSakHendelser(sak.id)
                    .any { it.tidligereHendelseId == hendelseId || it.originalKvittering == råKvittering.originalKvittering }
            ) {
                // jah: Vi forventer i utgangspunktet at dette veldig sjeldent skal inntreffe.
                // Det kan skje dersom oppdrag sender flere kvitteringer på samme utbetalingId, eller dersom vi lagrer en rå hendelse, men ikke klarer acke mot IBM mq. Vi gjør ingen dedup i rå kvittering steget.
                log.error("Vi har allerede knyttet den rå kvitteringen til en sak. Denne vil ikke prøves på nytt. Hendelse $hendelseId, sak ${sak.id}")
                hendelsekonsumenterRepo.lagre(
                    hendelseId = hendelseId,
                    konsumentId = konsumentId,
                )
                return Unit.right()
            }
            when (utbetaling) {
                // Opphørsmeldingen er funnet over. Rent historisk opphør har ingen ordinær utbetalingsrad.
                null -> knyttKvitteringTilHistoriskOpphør(
                    råKvittering = råKvittering,
                    sak = sak,
                    utbetalingId = utbetalingId,
                    utbetalingsstatus = utbetalingsstatus,
                    correlationId = correlationId,
                )

                is Utbetaling.SimulertUtbetaling,
                is Utbetaling.UtbetalingForSimulering,
                -> throw IllegalStateException("Kunne ikke prosessere utbetalingskvittering: Utbetalingen skal ikke være i tilstanden ${utbetaling::class.simpleName}. Denne vil prøves på nytt.")

                is Utbetaling.OversendtUtbetaling.MedKvittering -> {
                    råKvittering.prosesserAlleredeKvittertUtbetaling(
                        sak = sak,
                        hendelseId = hendelseId,
                        utbetaling = utbetaling,
                        utbetalingsstatus = utbetalingsstatus,
                        utbetalingId = utbetalingId,
                        konsumentId = konsumentId,
                        correlationId = correlationId,
                    )
                }

                is Utbetaling.OversendtUtbetaling.UtenKvittering -> {
                    knyttFørsteKvitteringTilOrdinærUtbetaling(
                        råKvittering = råKvittering,
                        sak = sak,
                        utbetalingId = utbetalingId,
                        utbetalingsstatus = utbetalingsstatus,
                        correlationId = correlationId,
                    )
                }
            }
        }.onLeft {
            log.error(
                "Kunne ikke prosessere utbetalingskvittering: Det ble kastet en exception for hendelsen $hendelseId",
                it,
            )
        }
    }

    private fun knyttKvitteringTilHistoriskOpphør(
        råKvittering: RåUtbetalingskvitteringhendelse,
        sak: Sak,
        utbetalingId: UUID30,
        utbetalingsstatus: Kvittering.Utbetalingsstatus,
        correlationId: CorrelationId,
    ) {
        sessionFactory.withTransactionContext { tx ->
            lagreSakskvitteringOgMarkerRåhendelse(råKvittering, sak, utbetalingId, utbetalingsstatus, correlationId, tx)
        }
    }

    private fun knyttFørsteKvitteringTilOrdinærUtbetaling(
        råKvittering: RåUtbetalingskvitteringhendelse,
        sak: Sak,
        utbetalingId: UUID30,
        utbetalingsstatus: Kvittering.Utbetalingsstatus,
        correlationId: CorrelationId,
    ) {
        sessionFactory.withTransactionContext { tx ->
            val sakskvittering = lagreSakskvitteringOgMarkerRåhendelse(
                råKvittering,
                sak,
                utbetalingId,
                utbetalingsstatus,
                correlationId,
                tx,
            )
            utbetalingService.oppdaterMedKvittering(
                utbetalingId = utbetalingId,
                kvittering = sakskvittering.kvittering,
                sessionContext = tx,
            )
        }
    }

    private fun lagreSakskvitteringOgMarkerRåhendelse(
        råKvittering: RåUtbetalingskvitteringhendelse,
        sak: Sak,
        utbetalingId: UUID30,
        utbetalingsstatus: Kvittering.Utbetalingsstatus,
        correlationId: CorrelationId,
        transaksjon: TransactionContext,
    ): UtbetalingskvitteringPåSakHendelse {
        val hendelsePåSak = råKvittering.tilKvitteringPåSakHendelse(
            nesteVersjon = sak.versjon.inc(),
            sakId = sak.id,
            utbetalingId = utbetalingId,
            utbetalingsstatus = utbetalingsstatus,
            clock = clock,
            tidligereHendelseId = råKvittering.hendelseId,
        )
        utbetalingKvitteringRepo.lagreUtbetalingskvitteringPåSakHendelse(
            hendelse = hendelsePåSak,
            meta = DefaultHendelseMetadata.fraCorrelationId(correlationId),
            sessionContext = transaksjon,
        )
        hendelsekonsumenterRepo.lagre(
            hendelseId = råKvittering.hendelseId,
            konsumentId = konsumentId,
            context = transaksjon,
        )
        return hendelsePåSak
    }

    private fun RåUtbetalingskvitteringhendelse.prosesserAlleredeKvittertUtbetaling(
        sak: Sak,
        hendelseId: HendelseId,
        utbetaling: Utbetaling.OversendtUtbetaling.MedKvittering,
        utbetalingsstatus: Kvittering.Utbetalingsstatus,
        utbetalingId: UUID30,
        konsumentId: HendelseskonsumentId,
        correlationId: CorrelationId,
    ) {
        val hendelsePåSak = this.tilKvitteringPåSakHendelse(
            nesteVersjon = sak.versjon.inc(),
            sakId = sak.id,
            utbetalingId = utbetalingId,
            utbetalingsstatus = utbetalingsstatus,
            clock = clock,
            tidligereHendelseId = this.hendelseId,
        )
        val saksnummer = sak.saksnummer
        // Vi har allerede ignorert denne hendelsen dersom den er a) allerede har en hendelse knyttet til denne hendelsen eller b) allerede har en hendelse knyttet til denne originale kvitteringen (XMLen).
        // Så her vurderer vi om vi kun skal lagre sakshendelsen eller også (overlagre) kvitteringen på utbetalingen.
        if (utbetaling.kvittering.originalKvittering == originalKvittering) {
            log.error("Utbetaling med id $utbetalingId på sak $saksnummer er allerede kvittert med samme kvittering, men siden vi mangler sakshendelsen, oppretter vi den.")
            sessionFactory.withTransactionContext { tx ->
                utbetalingKvitteringRepo.lagreUtbetalingskvitteringPåSakHendelse(
                    hendelsePåSak,
                    DefaultHendelseMetadata.fraCorrelationId(correlationId),
                    tx,
                )
                hendelsekonsumenterRepo.lagre(
                    hendelseId = hendelseId,
                    konsumentId = konsumentId,
                    context = tx,
                )
            }
        } else {
            log.error("Utbetaling med id $utbetalingId på sak $saksnummer er allerede kvittert, men med andre data. Oppretter erstatningshendelse.")
            sessionFactory.withTransactionContext { tx ->
                utbetalingKvitteringRepo.lagreUtbetalingskvitteringPåSakHendelse(
                    hendelsePåSak,
                    DefaultHendelseMetadata.fraCorrelationId(correlationId),
                    tx,
                )
                hendelsekonsumenterRepo.lagre(
                    hendelseId = hendelseId,
                    konsumentId = konsumentId,
                    context = tx,
                )
                utbetalingService.oppdaterMedKvittering(
                    utbetalingId = utbetalingId,
                    kvittering = hendelsePåSak.kvittering,
                    sessionContext = tx,
                )
            }
        }
    }
}
