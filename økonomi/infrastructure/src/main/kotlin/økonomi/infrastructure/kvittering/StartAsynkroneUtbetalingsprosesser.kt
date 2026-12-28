package økonomi.infrastructure.kvittering

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.dataformat.xml.JacksonXmlModule
import com.fasterxml.jackson.dataformat.xml.XmlMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.KotlinModule
import no.nav.su.se.bakover.common.infrastructure.JobberOgConsumers
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.jms.JmsConfig
import no.nav.su.se.bakover.common.infrastructure.job.RunCheckFactory
import økonomi.domain.utbetaling.UtbetalingRepo
import økonomi.infrastructure.kvittering.consumer.UtbetalingKvitteringIbmMqConsumer
import økonomi.infrastructure.kvittering.job.KontrollerUkvitterteUtbetalingerJob
import økonomi.infrastructure.kvittering.job.LokalKvitteringJob
import økonomi.infrastructure.kvittering.job.UtbetalingskvitteringshendelseJob
import økonomi.infrastructure.kvittering.lokal.LokalKvitteringService
import java.time.Clock
import java.time.Duration

/**
 * Starter asynkrone utbetalingsprosesser som:
 * - Lytter på kø for kvitteringer fra oppdrag
 * - Jobb for å knytte kvittering til sak og utbetaling
 * - TODO jah: Legg inn avstemming-consumer her
 */
fun startAsynkroneUtbetalingsprosesser(
    utbetalingskvitteringKomponenter: UtbetalingskvitteringKomponenter,
    oppdragConfig: ApplicationConfig.OppdragConfig,
    jmsConfig: JmsConfig,
    utbetalingRepo: UtbetalingRepo,
    runCheckFactory: RunCheckFactory,
    initalDelay: () -> Duration,
    runtimeEnvironment: ApplicationConfig.RuntimeEnvironment,
    clock: Clock,
    hentUkvitterteHistoriskeOpphør: () -> List<String> = { emptyList() },
): JobberOgConsumers {
    return if (runtimeEnvironment.erNais()) {
        JobberOgConsumers(
            consumers = listOf(
                // Har en init som starter consumern.
                UtbetalingKvitteringIbmMqConsumer(
                    kvitteringQueueName = oppdragConfig.utbetaling.mqReplyTo,
                    globalJmsContext = jmsConfig.jmsContext ?: throw IllegalArgumentException("Må ha jmscontext for prod"),
                    råKvitteringService = utbetalingskvitteringKomponenter.råKvitteringService,
                ),
            ),
            jobs = listOf(
                UtbetalingskvitteringshendelseJob.startJob(
                    knyttKvitteringTilSakOgUtbetalingService = utbetalingskvitteringKomponenter.knyttKvitteringTilSakOgUtbetalingService,
                    initialDelay = initalDelay(),
                    intervall = Duration.ofMinutes(1),
                    runCheckFactory = runCheckFactory,
                    ferdigstillVedtakEtterMottattKvitteringKonsument = utbetalingskvitteringKomponenter.ferdigstillVedtakEtterMottattKvitteringKonsument,
                ),
                KontrollerUkvitterteUtbetalingerJob.startJob(
                    utbetalingRepo = utbetalingRepo,
                    clock = clock,
                    initialDelay = initalDelay(),
                    intervall = Duration.ofHours(1),
                    maksVentetid = Duration.ofHours(2),
                    runCheckFactory = runCheckFactory,
                    ordinærÅpningstidOppdrag = oppdragConfig.ordinærÅpningstid,
                ),
            ),
        )
    } else {
        val lokalKvitteringService = LokalKvitteringService(
            utbetalingRepo = utbetalingRepo,
            råKvitteringService = utbetalingskvitteringKomponenter.råKvitteringService,
            knyttKvitteringTilSakOgUtbetalingService = utbetalingskvitteringKomponenter.knyttKvitteringTilSakOgUtbetalingService,
            ferdigstillVedtakEtterMottattKvitteringKonsument = utbetalingskvitteringKomponenter.ferdigstillVedtakEtterMottattKvitteringKonsument,
            hentUkvitterteHistoriskeOpphør = hentUkvitterteHistoriskeOpphør,
        )
        JobberOgConsumers(
            consumers = emptyList(),
            jobs = listOf(
                LokalKvitteringJob.startJob(
                    lokalKvitteringService = lokalKvitteringService,
                    intervall = Duration.ofMinutes(5),
                    initialDelay = initalDelay(),
                ),
            ),
        )
    }
}

val xmlMapperForUtbetalingskvittering: XmlMapper =
    XmlMapper(JacksonXmlModule().apply { setDefaultUseWrapper(false) }).apply {
        registerModule(KotlinModule.Builder().build())
        registerModule(JavaTimeModule())
        disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
    }
