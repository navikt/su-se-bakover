package no.nav.su.se.bakover.service.søknad

import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.forsteside.ForstesideGeneratorService
import dokument.domain.journalføring.søknad.JournalførSøknadClient
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakFactory
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.Kode6Vurdering
import no.nav.su.se.bakover.domain.søknad.SøknadRepo
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.SøknadInnhold
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingRepo
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.defaultMock
import no.nav.su.se.bakover.test.fixedClock
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import person.domain.PersonService
import java.time.Clock

/**
 * Kjører verifyNoMoreInteractions() etter runTest
 */
internal data class SøknadServiceOgMocks(
    val søknadRepo: SøknadRepo = defaultMock(),
    val søknadsbehandlingRepo: SøknadsbehandlingRepo = defaultMock(),
    val sakService: SakService = defaultMock(),
    val sakFactory: SakFactory = SakFactory(clock = fixedClock),
    val pdfKlient: PensjonPdfByggerKlient = defaultMock(),
    val journalførSøknadClient: JournalførSøknadClient = defaultMock(),
    val personService: PersonService = defaultMock(),
    val oppgaveService: OppgaveService = defaultMock(),
    val clock: Clock = fixedClock,
    val sessionFactory: SessionFactory = TestSessionFactory(),
    val sakStatistikkService: SakStatistikkService = mock {
        val kode6Vurdering = Kode6Vurdering(false)
        on { vurderKode6ForSøknad(any<SøknadInnhold>(), any()) } doReturn kode6Vurdering
        on { vurderKode6ForSøknadMedSystembruker(any<Sak>(), any<SøknadInnhold>()) } doReturn kode6Vurdering
    },
    val forstesideGeneratorService: ForstesideGeneratorService = mock(),
) {
    val service = SøknadServiceImpl(
        søknadRepo = søknadRepo,
        sakService = sakService,
        sakFactory = sakFactory,
        pdfByggerKlient = pdfKlient,
        journalførSøknadClient = journalførSøknadClient,
        personService = personService,
        oppgaveService = oppgaveService,
        søknadsbehandlingRepo = søknadsbehandlingRepo,
        clock = fixedClock,
        sessionFactory = sessionFactory,
        sakStatistikkService = sakStatistikkService,
        forstesideGeneratorService = forstesideGeneratorService,
    )

    fun allMocks() = listOf(
        søknadRepo,
        sakService,
        pdfKlient,
        journalførSøknadClient,
        personService,
        oppgaveService,
        forstesideGeneratorService,
    ).toTypedArray()

    fun verifyNoMoreInteractions() {
        org.mockito.kotlin.verifyNoMoreInteractions(
            *allMocks(),
        )
    }
}
