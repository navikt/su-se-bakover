package no.nav.su.se.bakover.web.services

import no.nav.su.se.bakover.client.Clients
import no.nav.su.se.bakover.client.JournalførClients
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionFactory
import no.nav.su.se.bakover.domain.DatabaseRepos
import no.nav.su.se.bakover.test.applicationConfig
import no.nav.su.se.bakover.test.defaultMock
import no.nav.su.se.bakover.test.formuegrenserFactoryTestPåDato
import no.nav.su.se.bakover.test.persistence.dbMetricsStub
import no.nav.su.se.bakover.test.satsFactoryTestPåDato
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import java.time.Clock

internal class ServiceBuilderTest {

    @Test
    fun `StatistikkService observerer SakService`() {
        ServiceBuilder.build(
            databaseRepos = DatabaseRepos(
                avstemming = mock(),
                utbetaling = mock(),
                søknad = mock(),
                sak = mock(),
                person = mock(),
                søknadsbehandling = mock(),
                revurderingRepo = mock(),
                vedtakRepo = mock(),
                personhendelseRepo = mock(),
                dokumentRepo = mock(),
                nøkkeltallRepo = mock(),
                sessionFactory = mock<PostgresSessionFactory>(),
                klageRepo = mock(),
                klageinstanshendelseRepo = mock(),
                reguleringRepo = defaultMock(),
                sendPåminnelseNyStønadsperiodeJobRepo = mock(),
                hendelseRepo = mock(),
                utenlandsoppholdRepo = mock(),
                dokumentSkattRepo = mock(),
                institusjonsoppholdHendelseRepo = mock(),
                oppgaveHendelseRepo = mock(),
                hendelsekonsumenterRepo = mock(),
                dokumentHendelseRepo = mock(),
                mock(),
                sakStatistikkRepo = mock(),
                statistikkVisningRepo = mock(),
                mock(),
                mock(),
                mock(),
                mock(),
                reguleringKjøringRepo = mock(),
                reguleringKjøringFremgangRepo = mock(),
                eksternReguleringPerioderRepo = mock(),
                reguleringStatusRepo = mock(),
                notatRepo = mock(),
                vedleggRepo = mock(),
                kontrollsamtaleNotatRepo = mock(),
                jobbKjøringRepo = mock(),
                tilbakekrevingsbehandlingRepo = mock(),
            ),
            clients = Clients(
                azureAd = mock(),
                personOppslag = mock(),
                pdfGenerator = mock(),
                journalførClients = JournalførClients(
                    skattedokumentUtenforSak = mock(),
                    skattedokumentPåSak = mock(),
                    brev = mock(),
                    søknad = mock(),
                    vedtaksnotat = mock(),
                    journalførKontrollnotatClient = mock(),
                ),
                oppgaveClient = mock(),
                oppgaveV2Client = mock(),
                kodeverk = mock(),
                simuleringClient = mock(),
                historiskSimuleringClient = mock(),
                utbetalingPublisher = mock(),
                dokDistFordeling = mock(),
                avstemmingPublisher = mock(),
                identClient = mock(),
                kontaktOgReservasjonsregister = mock(),
                leaderPodLookup = mock(),
                klageClient = mock(),
                queryJournalpostClient = mock(),
                skatteOppslag = mock(),
                pesysklient = mock(),
                aapApiInternClient = mock(),
                suProxyClient = mock(),
                regoppslagKlient = mock(),
                clamavClient = mock(),
                supstonadHistoriskClient = mock(),
                forstesideGeneratorClient = mock(),
                pdfByggerKlient = mock(),
            ),
            clock = Clock.systemUTC(),
            satsFactory = satsFactoryTestPåDato(),
            formuegrenserFactory = formuegrenserFactoryTestPåDato(),
            applicationConfig = applicationConfig(),
            dbMetrics = dbMetricsStub,
            sakStatistikkRepo = mock(),
        )
    }
}
