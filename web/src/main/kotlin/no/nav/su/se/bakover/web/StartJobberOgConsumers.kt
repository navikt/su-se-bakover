package no.nav.su.se.bakover.web

import no.nav.su.se.bakover.client.Clients
import no.nav.su.se.bakover.common.domain.extensions.next
import no.nav.su.se.bakover.common.domain.tid.april
import no.nav.su.se.bakover.common.domain.tid.august
import no.nav.su.se.bakover.common.domain.tid.februar
import no.nav.su.se.bakover.common.domain.tid.januar
import no.nav.su.se.bakover.common.domain.tid.juli
import no.nav.su.se.bakover.common.domain.tid.juni
import no.nav.su.se.bakover.common.domain.tid.mai
import no.nav.su.se.bakover.common.domain.tid.mars
import no.nav.su.se.bakover.common.domain.tid.november
import no.nav.su.se.bakover.common.domain.tid.oktober
import no.nav.su.se.bakover.common.domain.tid.september
import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.infrastructure.JobberOgConsumers
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig
import no.nav.su.se.bakover.common.infrastructure.config.ApplicationConfig.NaisCluster
import no.nav.su.se.bakover.common.infrastructure.jms.JmsConfig
import no.nav.su.se.bakover.common.infrastructure.job.RunCheckFactory
import no.nav.su.se.bakover.common.infrastructure.persistence.DbMetrics
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionFactory
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.database.historisk.HistoriskInfotrygdRevurderingPostgresRepo
import no.nav.su.se.bakover.dokument.infrastructure.Dokumentkomponenter
import no.nav.su.se.bakover.domain.DatabaseRepos
import no.nav.su.se.bakover.institusjonsopphold.application.service.EksternInstitusjonsoppholdKonsument
import no.nav.su.se.bakover.institusjonsopphold.application.service.OpprettOppgaverForInstitusjonsoppholdshendelser
import no.nav.su.se.bakover.institusjonsopphold.presentation.InstitusjonsoppholdConsumer
import no.nav.su.se.bakover.institusjonsopphold.presentation.InstitusjonsoppholdOppgaveJob
import no.nav.su.se.bakover.kontrollsamtale.infrastructure.jobs.ForsøkJournalføringKontrollnotatJob
import no.nav.su.se.bakover.kontrollsamtale.infrastructure.jobs.KontrollsamtaleinnkallingJob
import no.nav.su.se.bakover.kontrollsamtale.infrastructure.jobs.StansYtelseVedManglendeOppmøteKontrollsamtaleJob
import no.nav.su.se.bakover.presentation.job.DokumentJobber
import no.nav.su.se.bakover.service.dokument.DistribuerDokumentService
import no.nav.su.se.bakover.service.dokument.JournalførDokumentService
import no.nav.su.se.bakover.service.journalføring.JournalføringService
import no.nav.su.se.bakover.service.skatt.JournalførSkattDokumentService
import no.nav.su.se.bakover.service.søknad.job.FiksSøknader
import no.nav.su.se.bakover.web.services.FssProxyJob
import no.nav.su.se.bakover.web.services.SendPåminnelseNyStønadsperiodeJob
import no.nav.su.se.bakover.web.services.Services
import no.nav.su.se.bakover.web.services.avstemming.GrensesnittsavstemingJob
import no.nav.su.se.bakover.web.services.avstemming.KonsistensavstemmingJob
import no.nav.su.se.bakover.web.services.dokument.DistribuerDokumentJob
import no.nav.su.se.bakover.web.services.dokument.JournalførDokumentJob
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragsSjekkenJob
import no.nav.su.se.bakover.web.services.klage.klageinstans.KlageinstanshendelseConsumer
import no.nav.su.se.bakover.web.services.klage.klageinstans.KlageinstanshendelseJob
import no.nav.su.se.bakover.web.services.klage.klageinstans.KontrollerGamleOversendteKlagerJob
import no.nav.su.se.bakover.web.services.personhendelser.PersonhendelseAutomatiskJob
import no.nav.su.se.bakover.web.services.personhendelser.PersonhendelseConsumer
import no.nav.su.se.bakover.web.services.personhendelser.PersonhendelseOppgaveJob
import no.nav.su.se.bakover.web.services.regulering.RetryIverksettReguleringJob
import no.nav.su.se.bakover.web.services.statistikk.GenererStatistikkvisningJob
import no.nav.su.se.bakover.web.services.statistikk.LagStønadstatistikkForMånedJob
import no.nav.su.se.bakover.web.services.statistikk.SakstatistikkTilBigQuery
import no.nav.su.se.bakover.web.services.statistikk.SøknadStatistikk
import no.nav.su.se.bakover.web.services.tilbakekreving.LokalMottaKravgrunnlagJob
import org.apache.kafka.clients.consumer.KafkaConsumer
import tilbakekreving.presentation.Tilbakekrevingskomponenter
import tilbakekreving.presentation.consumer.KravgrunnlagIbmMqConsumer
import tilbakekreving.presentation.job.Tilbakekrevingsjobber
import økonomi.infrastructure.kvittering.UtbetalingskvitteringKomponenter
import økonomi.infrastructure.kvittering.consumer.kvitteringXmlTilSaksnummerOgUtbetalingId
import økonomi.infrastructure.kvittering.startAsynkroneUtbetalingsprosesser
import økonomi.infrastructure.kvittering.xmlMapperForUtbetalingskvittering
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date

fun startJobberOgConsumers(
    services: Services,
    clients: Clients,
    databaseRepos: DatabaseRepos,
    applicationConfig: ApplicationConfig,
    jmsConfig: JmsConfig,
    clock: Clock,
    dbMetrics: DbMetrics,
    tilbakekrevingskomponenter: Tilbakekrevingskomponenter,
    dokumentKomponenter: Dokumentkomponenter,
    distribuerDokumentService: DistribuerDokumentService,
): JobberOgConsumers {
    val runCheckFactory = RunCheckFactory(
        leaderPodLookup = clients.leaderPodLookup,
        applicationConfig = applicationConfig,
        clock = clock,
    )

    if (runCheckFactory.leaderPod().shouldRun()) {
        services.supstonadHistoriskService.ryddOppPågåendeImportVedOppstart()
        services.supstonadHistoriskService.ryddOppPågåendeProjeksjonVedOppstart(Tidspunkt.now(clock))
    }

    val journalførDokumentService = JournalførDokumentService(
        journalførBrevClient = clients.journalførClients.brev,
        dokumentRepo = databaseRepos.dokumentRepo,
        sakService = services.sak,
    )

    val journalførDokumentSkattService = JournalførSkattDokumentService(
        journalførSkattedokumentPåSakClient = clients.journalførClients.skattedokumentPåSak,
        journalførSkattedokumentUtenforSakClient = clients.journalførClients.skattedokumentUtenforSak,
        sakService = services.sak,
        dokumentSkattRepo = databaseRepos.dokumentSkattRepo,
    )

    val initialDelay = InitialDelay(applicationConfig.runtimeEnvironment)

    val utbetalingskvitteringKomponenter = UtbetalingskvitteringKomponenter.create(
        sakService = services.sak,
        sessionFactory = databaseRepos.sessionFactory,
        clock = clock,
        hendelsekonsumenterRepo = databaseRepos.hendelsekonsumenterRepo,
        hendelseRepo = databaseRepos.hendelseRepo,
        dbMetrics = dbMetrics,
        utbetalingService = services.utbetaling,
        ferdigstillVedtakService = services.ferdigstillVedtak,
        historiskOpphør = services.historiskInfotrygdRevurderingService,
        xmlMapperForUtbetalingskvittering = kvitteringXmlTilSaksnummerOgUtbetalingId(
            xmlMapperForUtbetalingskvittering,
        ),
    )
    val oppdragJobberOgConsumers = startAsynkroneUtbetalingsprosesser(
        utbetalingskvitteringKomponenter = utbetalingskvitteringKomponenter,
        oppdragConfig = applicationConfig.oppdrag,
        jmsConfig = jmsConfig,
        initalDelay = initialDelay::next,
        runCheckFactory = runCheckFactory,
        runtimeEnvironment = applicationConfig.runtimeEnvironment,
        utbetalingRepo = databaseRepos.utbetaling,
        clock = clock,
        hentUkvitterteHistoriskeOpphør = if (applicationConfig.runtimeEnvironment == ApplicationConfig.RuntimeEnvironment.Local) {
            HistoriskInfotrygdRevurderingPostgresRepo(
                sessionFactory = databaseRepos.sessionFactory as PostgresSessionFactory,
                dbMetrics = dbMetrics,
            )::hentUkvitterteOpphørsmeldingerForLokalKvittering
        } else {
            { emptyList() }
        },
    )

    return when (applicationConfig.runtimeEnvironment) {
        ApplicationConfig.RuntimeEnvironment.Prod,
        ApplicationConfig.RuntimeEnvironment.Dev,
        -> naisJobberOgConsumers(
            services = services,
            databaseRepos = databaseRepos,
            applicationConfig = applicationConfig,
            clock = clock,
            runCheckFactory = runCheckFactory,
            dokumentKomponenter = dokumentKomponenter,
            distribuerDokumentService = distribuerDokumentService,
            initialDelay = initialDelay,
            journalførDokumentService = journalførDokumentService,
            journalførDokumentSkattService = journalførDokumentSkattService,
            jmsConfig = jmsConfig,
            tilbakekrevingskomponenter = tilbakekrevingskomponenter,
            clients = clients,
        )

        ApplicationConfig.RuntimeEnvironment.Local ->
            localJobberOgConsumers(
                initialDelay,
                runCheckFactory,
                journalførDokumentService,
                journalførDokumentSkattService,
                distribuerDokumentService,
                services,
                clock,
                databaseRepos,
                tilbakekrevingskomponenter,
                dokumentKomponenter,
            )

        ApplicationConfig.RuntimeEnvironment.Test -> JobberOgConsumers(
            jobs = emptyList(),
            consumers = emptyList(),
        )
    }.plus(oppdragJobberOgConsumers)
}

private fun localJobberOgConsumers(
    initialDelay: InitialDelay,
    runCheckFactory: RunCheckFactory,
    journalførDokumentService: JournalførDokumentService,
    journalførDokumentSkattService: JournalførSkattDokumentService,
    distribuerDokumentService: DistribuerDokumentService,
    services: Services,
    clock: Clock,
    databaseRepos: DatabaseRepos,
    tilbakekrevingskomponenter: Tilbakekrevingskomponenter,
    dokumentKomponenter: Dokumentkomponenter,
): JobberOgConsumers {
    val jobber = listOf(
        JournalførDokumentJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
            journalføringService = JournalføringService(
                journalførDokumentService = journalførDokumentService,
                journalførSkattDokumentService = journalførDokumentSkattService,
            ),
        ),

        DistribuerDokumentJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
            distribueringService = distribuerDokumentService,
        ),

        GrensesnittsavstemingJob.startJob(
            avstemmingService = services.avstemming,
            starttidspunkt = Date.from(Instant.now(clock).plusSeconds(initialDelay.next().toSeconds())),
            periode = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
        ),

        /*
        SOS: Disablet da den ikke kjøres pga manglende datoer lokalt.
        KonsistensavstemmingJob.startJob(
            avstemmingService = services.avstemming,
            kjøreplan = emptySet(),
            initialDelay = initialDelay.next(),
            periode = Duration.ofMinutes(5),
            clock = clock,
            runCheckFactory = runCheckFactory,
        ),*/

        KlageinstanshendelseJob.startJob(
            klageinstanshendelseService = services.klageinstanshendelseService,
            initialDelay = initialDelay.next(),
            periode = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
        ),

        PersonhendelseOppgaveJob.startJob(
            personhendelseService = services.personhendelseService,
            periode = Duration.ofMinutes(5),
            initialDelay = initialDelay.next(),
            runCheckFactory = runCheckFactory,
        ),

        PersonhendelseAutomatiskJob.startJob(
            personhendelseService = services.personhendelseService,
            periode = Duration.ofMinutes(5),
            initialDelay = initialDelay.next(),
            runCheckFactory = runCheckFactory,
        ),

        KontrollsamtaleinnkallingJob.startJob(
            kontrollsamtaleService = services.kontrollsamtaleSetup.kontrollsamtaleService,
            starttidspunkt = Date.from(Instant.now(clock).plusSeconds(initialDelay.next().toSeconds())),
            periode = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
        ),

        LokalMottaKravgrunnlagJob.startJob(
            initialDelay = initialDelay.next(),
            intervall = Duration.ofMinutes(5),
            sessionFactory = databaseRepos.sessionFactory,
            service = tilbakekrevingskomponenter.services.råttKravgrunnlagService,
            clock = clock,
        ),

        Tilbakekrevingsjobber.startJob(
            knyttKravgrunnlagTilSakOgUtbetalingKonsument = tilbakekrevingskomponenter.services.knyttKravgrunnlagTilSakOgUtbetalingKonsument,
            opprettOppgaveKonsument = tilbakekrevingskomponenter.services.opprettOppgaveForTilbakekrevingshendelserKonsument,
            genererDokumenterForForhåndsvarselKonsument = tilbakekrevingskomponenter.services.genererDokumentForForhåndsvarselTilbakekrevingKonsument,
            lukkOppgaveKonsument = tilbakekrevingskomponenter.services.lukkOppgaveForTilbakekrevingshendelserKonsument,
            oppdaterOppgaveKonsument = tilbakekrevingskomponenter.services.oppdaterOppgaveForTilbakekrevingshendelserKonsument,
            genererVedtaksbrevTilbakekrevingKonsument = tilbakekrevingskomponenter.services.vedtaksbrevTilbakekrevingKonsument,
            initialDelay = initialDelay.next(),
            intervall = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
        ),

        DokumentJobber.startJob(
            initialDelay = initialDelay.next(),
            intervall = Duration.ofMinutes(5),
            runCheckFactory = runCheckFactory,
            journalførtDokumentHendelserKonsument = dokumentKomponenter.services.journalførtDokumentHendelserKonsument,
            distribuerDokumentHendelserKonsument = dokumentKomponenter.services.distribuerDokumentHendelserKonsument,
        ),

        SendPåminnelseNyStønadsperiodeJob.startJob(
            intervall = Duration.ofMinutes(5),
            initialDelay = initialDelay.next(),
            sendPåminnelseService = services.sendPåminnelserOmNyStønadsperiodeService,
            runCheckFactory = runCheckFactory,
        ),

        StansYtelseVedManglendeOppmøteKontrollsamtaleJob.startJob(
            intervall = Duration.ofMinutes(5),
            initialDelay = initialDelay.next(),
            service = services.kontrollsamtaleSetup.utløptFristForKontrollsamtaleService,
            runCheckFactory = runCheckFactory,
        ),

        LagStønadstatistikkForMånedJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(5, ChronoUnit.MINUTES),
            runCheckFactory = runCheckFactory,
            stønadStatistikkJobService = services.stønadStatistikkJobService,
        ),
        ForsøkJournalføringKontrollnotatJob.startJob(
            intervall = Duration.ofMinutes(5),
            initialDelay = initialDelay.next(),
            service = services.kontrollsamtaleNotatService,
            runCheckFactory = runCheckFactory,
        ),

    )
    return JobberOgConsumers(
        jobs = jobber,
        // Vi starter ikke consumers lokalt. Disse må emuleres manuelt eller erstattes av jobber. Som f.eks. LokalMottaKravgrunnlagJob
        consumers = emptyList(),
    )
}

/*
    NB: Alle jobber som skal kjøre på et gitt tidspunkt kan ikke kjøre samtidig som vi tar backup av databasen da den er unavailable da.
    se autoBackupHour: 3 i prod-gcp.yaml. Det betyr at backup kjører 03:00 om natten så IKKE skeduler jobber som trenger database connections
    ZonedDateTime...next( brukes her for å spesifisere et tidspunkt.
    Gjelder blant annet SakstatistikkTilBigQuery og GrensesnittsavstemingJob og KontrollsamtaleinnkallingJob
 */
private fun naisJobberOgConsumers(
    services: Services,
    databaseRepos: DatabaseRepos,
    applicationConfig: ApplicationConfig,
    clock: Clock,
    runCheckFactory: RunCheckFactory,
    dokumentKomponenter: Dokumentkomponenter,
    distribuerDokumentService: DistribuerDokumentService,
    initialDelay: InitialDelay,
    journalførDokumentService: JournalførDokumentService,
    journalførDokumentSkattService: JournalførSkattDokumentService,
    jmsConfig: JmsConfig,
    tilbakekrevingskomponenter: Tilbakekrevingskomponenter,
    clients: Clients,
): JobberOgConsumers {
    val isProd = applicationConfig.naisCluster == NaisCluster.Prod

    val jobber = listOfNotNull(
        InstitusjonsoppholdOppgaveJob.startJob(
            hendelseskonsument = OpprettOppgaverForInstitusjonsoppholdshendelser(
                oppgaveService = services.oppgave,
                institusjonsoppholdHendelseRepo = databaseRepos.institusjonsoppholdHendelseRepo,
                oppgaveHendelseRepo = databaseRepos.oppgaveHendelseRepo,
                hendelseRepo = databaseRepos.hendelseRepo,
                sakRepo = databaseRepos.sak,
                clock = clock,
                sessionFactory = databaseRepos.sessionFactory,
                hendelsekonsumenterRepo = databaseRepos.hendelsekonsumenterRepo,
            ),
            periode = if (isProd) {
                Duration.of(1, ChronoUnit.HOURS)
            } else {
                Duration.of(15, ChronoUnit.MINUTES)
            },
            initialDelay = initialDelay.next(),
            runCheckFactory = runCheckFactory,
        ),

        FssProxyJob.startJob(
            initialDelay = Duration.of(1, ChronoUnit.SECONDS),
            periode = Duration.of(5, ChronoUnit.MINUTES),
            client = clients.suProxyClient,
        ),

        RetryIverksettReguleringJob.startJob(
            initialDelay = Duration.ofSeconds(10),
            periode = Duration.of(1, ChronoUnit.HOURS),
            reguleringRetryService = services.reguleringRetryService,
            runCheckFactory = runCheckFactory,
        ),

        SakstatistikkTilBigQuery.startJob(
            starttidspunkt = ZonedDateTime.now(zoneIdOslo).next(LocalTime.of(1, 0, 0)),
            periode = Duration.of(1, ChronoUnit.DAYS),
            runCheckFactory = runCheckFactory,
            sakStatistikkBigQueryService = services.sakstatistikkBigQueryService,
        ),

        KontrollerGamleOversendteKlagerJob.startJob(
            klageRepo = databaseRepos.klageRepo,
            initialDelay = initialDelay.next(),
            periode = Duration.ofHours(1),
            clock = clock,
            runCheckFactory = runCheckFactory,
        ),

        GenererStatistikkvisningJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.ofMinutes(1),
            runCheckFactory = runCheckFactory,
            service = services.statistikkVisningService,
        ),

        SøknadStatistikk.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(1, ChronoUnit.DAYS),
            runCheckFactory = runCheckFactory,
            søknadStatistikkService = services.søknadStatistikkService,
        ),

        LagStønadstatistikkForMånedJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(4, ChronoUnit.HOURS),
            runCheckFactory = runCheckFactory,
            stønadStatistikkJobService = services.stønadStatistikkJobService,
        ),

        JournalførDokumentJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(5, ChronoUnit.MINUTES),
            runCheckFactory = runCheckFactory,
            journalføringService = JournalføringService(
                journalførDokumentService = journalførDokumentService,
                journalførSkattDokumentService = journalførDokumentSkattService,
            ),
        ),

        DistribuerDokumentJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(5, ChronoUnit.MINUTES),
            runCheckFactory = runCheckFactory,
            distribueringService = distribuerDokumentService,
        ),

        GrensesnittsavstemingJob.startJob(
            avstemmingService = services.avstemming,
            starttidspunkt = ZonedDateTime.now(zoneIdOslo).next(LocalTime.of(1, 0, 0)),
            periode = Duration.of(1, ChronoUnit.DAYS),
            runCheckFactory = runCheckFactory,
        ),

        KonsistensavstemmingJob.startJob(
            avstemmingService = services.avstemming,
            kjøreplan = if (isProd) {
                setOf(
                    28.oktober(2022),
                    21.november(2022),
                    5.januar(2023),
                    30.januar(2023),
                    27.februar(2023),
                    28.mars(2023),
                    25.april(2023),
                    30.mai(2023),
                    29.juni(2023),
                    28.juli(2023),
                    30.august(2023),
                    29.september(2023),
                    30.oktober(2023),
                    22.november(2023),
                    // ------- 2024
                    4.januar(2024),
                    30.januar(2024),
                    28.februar(2024),
                    29.mars(2024),
                    25.april(2024),
                    24.mai(2024),
                    28.juni(2024),
                    30.juli(2024),
                    30.august(2024),
                    27.september(2024),
                    30.oktober(2024),
                    25.november(2024),
                    // ------- 2025
                    13.januar(2025),
                    30.januar(2025),
                    27.februar(2025),
                    27.mars(2025),
                    29.april(2025),
                    23.mai(2025),
                    27.juni(2025),
                    30.juli(2025),
                    1.september(2025),
                    29.september(2025),
                    30.oktober(2025),
                    21.november(2025),
                    // ----2026
                    7.januar(2026),
                    3.februar(2026),
                    3.mars(2026),
                    31.mars(2026),
                    27.april(2026),
                    2.juni(2026),
                    30.juni(2026),
                    3.august(2026),
                    1.september(2026),
                    1.oktober(2026),
                    3.november(2026),
                    24.november(2026),
                    // ------- 2027
                    7.januar(2027),
                    2.februar(2027),
                    2.mars(2027),
                    1.april(2027),
                    26.april(2027),
                    28.mai(2027),
                    1.juli(2027),
                    3.august(2027),
                    1.september(2027),
                    1.oktober(2027),
                    2.november(2027),
                    23.november(2027),
                )
            } else {
                emptySet()
            },
            initialDelay = initialDelay.next(),
            // Kjører hver fjerde time for å være rimelig sikker på at jobben faktisk blir kjørt
            periode = Duration.of(4, ChronoUnit.HOURS),
            clock = clock,
            runCheckFactory = runCheckFactory,
        ),

        KlageinstanshendelseJob.startJob(
            klageinstanshendelseService = services.klageinstanshendelseService,
            initialDelay = initialDelay.next(),
            periode = Duration.of(15, ChronoUnit.MINUTES),
            runCheckFactory = runCheckFactory,
        ),

        FradragsSjekkenJob.startJob(
            initialDelay = initialDelay.next(),
            periode = Duration.of(10, ChronoUnit.HOURS),
            fradragsSjekkenService = services.fradragsjobbenService,
            runJobCheck = runCheckFactory,
            clock = clock,
        ),

        PersonhendelseOppgaveJob.startJob(
            personhendelseService = services.personhendelseService,
            initialDelay = initialDelay.next(),
            periode = if (isProd) {
                Duration.of(5, ChronoUnit.HOURS)
            } else {
                Duration.of(15, ChronoUnit.MINUTES)
            },
            runCheckFactory = runCheckFactory,
        ),

        PersonhendelseAutomatiskJob.startJob(
            personhendelseService = services.personhendelseService,
            initialDelay = initialDelay.next(),
            periode = if (isProd) {
                Duration.of(5, ChronoUnit.HOURS)
            } else {
                Duration.of(5, ChronoUnit.MINUTES)
            },
            runCheckFactory = runCheckFactory,
        ),

        KontrollsamtaleinnkallingJob.startJob(
            kontrollsamtaleService = services.kontrollsamtaleSetup.kontrollsamtaleService,
            starttidspunkt = if (isProd) {
                ZonedDateTime.now(zoneIdOslo).next(LocalTime.of(7, 0, 0))
            } else {
                Date.from(Instant.now(clock))
            },
            periode = if (isProd) {
                Duration.of(6, ChronoUnit.HOURS)
            } else {
                Duration.of(15, ChronoUnit.MINUTES)
            },
            runCheckFactory = runCheckFactory,
        ),

        DokumentJobber.startJob(
            initialDelay = initialDelay.next(),
            intervall = Duration.ofMinutes(1),
            runCheckFactory = runCheckFactory,
            journalførtDokumentHendelserKonsument = dokumentKomponenter.services.journalførtDokumentHendelserKonsument,
            distribuerDokumentHendelserKonsument = dokumentKomponenter.services.distribuerDokumentHendelserKonsument,
        ),
        Tilbakekrevingsjobber.startJob(
            knyttKravgrunnlagTilSakOgUtbetalingKonsument = tilbakekrevingskomponenter.services.knyttKravgrunnlagTilSakOgUtbetalingKonsument,
            opprettOppgaveKonsument = tilbakekrevingskomponenter.services.opprettOppgaveForTilbakekrevingshendelserKonsument,
            genererDokumenterForForhåndsvarselKonsument = tilbakekrevingskomponenter.services.genererDokumentForForhåndsvarselTilbakekrevingKonsument,
            lukkOppgaveKonsument = tilbakekrevingskomponenter.services.lukkOppgaveForTilbakekrevingshendelserKonsument,
            oppdaterOppgaveKonsument = tilbakekrevingskomponenter.services.oppdaterOppgaveForTilbakekrevingshendelserKonsument,
            genererVedtaksbrevTilbakekrevingKonsument = tilbakekrevingskomponenter.services.vedtaksbrevTilbakekrevingKonsument,
            initialDelay = initialDelay.next(),
            intervall = Duration.ofMinutes(1),
            runCheckFactory = runCheckFactory,
        ),

        SendPåminnelseNyStønadsperiodeJob.startJob(
            intervall = Duration.of(4, ChronoUnit.HOURS),
            initialDelay = initialDelay.next(),
            sendPåminnelseService = services.sendPåminnelserOmNyStønadsperiodeService,
            runCheckFactory = runCheckFactory,
        ),

        StansYtelseVedManglendeOppmøteKontrollsamtaleJob.startJob(
            intervall = Duration.of(2, ChronoUnit.HOURS),
            initialDelay = initialDelay.next(),
            service = services.kontrollsamtaleSetup.utløptFristForKontrollsamtaleService,
            runCheckFactory = runCheckFactory,
        ),

        FiksSøknader.startJob(
            intervall = Duration.of(1, ChronoUnit.HOURS),
            initialDelay = initialDelay.next(),
            søknadService = services.søknad,
            runCheckFactory = runCheckFactory,
        ),

        ForsøkJournalføringKontrollnotatJob.startJob(
            intervall = Duration.ofMinutes(1),
            initialDelay = initialDelay.next(),
            service = services.kontrollsamtaleNotatService,
            runCheckFactory = runCheckFactory,
        ),

    )

    val consumers = listOfNotNull(
        InstitusjonsoppholdConsumer(
            config = applicationConfig.institusjonsoppholdKafkaConfig,
            institusjonsoppholdService = EksternInstitusjonsoppholdKonsument(
                institusjonsoppholdHendelseRepo = databaseRepos.institusjonsoppholdHendelseRepo,
                sakRepo = databaseRepos.sak,
                clock = clock,
            ),
        ),
        KravgrunnlagIbmMqConsumer(
            queueName = applicationConfig.oppdrag.tilbakekreving.mq.mottak,
            globalJmsContext = jmsConfig.jmsContext ?: throw IllegalArgumentException("Må ha jmscontext for prod"),
            service = tilbakekrevingskomponenter.services.råttKravgrunnlagService,
        ),
        PersonhendelseConsumer(
            consumer = KafkaConsumer(applicationConfig.kafkaConfig.consumerCfg.kafkaConfig),
            personhendelseService = services.personhendelseService,
            clock = clock,
        ),
        KlageinstanshendelseConsumer(
            consumer = KafkaConsumer(applicationConfig.kabalKafkaConfig.kafkaConfig),
            klageinstanshendelseService = services.klageinstanshendelseService,
            clock = clock,
        ),
    )
    return JobberOgConsumers(
        jobs = jobber,
        consumers = consumers,
    )
}
