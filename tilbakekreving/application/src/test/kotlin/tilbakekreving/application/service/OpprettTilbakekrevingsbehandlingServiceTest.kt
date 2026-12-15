package tilbakekreving.application.service

import arrow.core.left
import arrow.core.nonEmptyListOf
import arrow.core.right
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.domain.tid.februar
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.Kode6Vurdering
import no.nav.su.se.bakover.domain.vedtak.Avslagsvedtak
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.oppgave.domain.OppgaveHendelseRepo
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.TikkendeKlokke
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.correlationId
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedClockAt
import no.nav.su.se.bakover.test.hendelse.defaultHendelseMetadata
import no.nav.su.se.bakover.test.kravgrunnlag.sakMedUteståendeKravgrunnlag
import no.nav.su.se.bakover.test.saksbehandler
import no.nav.su.se.bakover.test.vedtakSøknadsbehandlingIverksattAvslagUtenBeregning
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import person.domain.PersonService
import tilbakekreving.application.service.opprett.OpprettTilbakekrevingsbehandlingService
import tilbakekreving.domain.OpprettetTilbakekrevingsbehandlingHendelse
import tilbakekreving.domain.TilbakekrevingsbehandlingRepo
import tilbakekreving.domain.opprettelse.KunneIkkeOppretteTilbakekrevingsbehandling
import tilbakekreving.domain.opprettelse.OpprettTilbakekrevingsbehandlingCommand
import tilgangstyring.application.TilgangstyringService
import java.time.Clock
import java.util.UUID

class OpprettTilbakekrevingsbehandlingServiceTest {

    @Test
    fun `oppretter ny manuell tilbakekrevingsbehandling`() {
        val clock = TikkendeKlokke(fixedClockAt(1.februar(2021)))

        val correlationId = correlationId()
        val opprettetAv = saksbehandler
        val brukerroller = nonEmptyListOf(Brukerrolle.Saksbehandler)

        val sakMedKravgrunnlag = sakMedUteståendeKravgrunnlag(clock = clock)
        val sakId = sakMedKravgrunnlag.id
        val kravgrunnlag = sakMedKravgrunnlag.uteståendeKravgrunnlag!!
        val tilgangstyringService = mock<TilgangstyringService> {
            on { assertHarTilgangTilSak(any()) } doReturn Unit.right()
        }
        val sakService = mock<SakService> {
            on { hentSak(any<UUID>()) } doReturn sakMedKravgrunnlag.right()
        }

        val mocks = mockedServices(
            tilgangstyringService = tilgangstyringService,
            sakService = sakService,
            clock = clock,
        )
        val vurdering = Kode6Vurdering(true)
        whenever(
            mocks.sakStatistikkService.vurderKode6ForTilbakekreving(any(), anyOrNull()),
        ).thenReturn(vurdering)

        mocks.service().opprett(
            command = OpprettTilbakekrevingsbehandlingCommand(
                sakId = sakId,
                opprettetAv = opprettetAv,
                correlationId = correlationId,
                brukerroller = brukerroller,
                klientensSisteSaksversjon = Hendelsesversjon(1),
                relatertId = UUID.randomUUID(),
            ),
        ).shouldBeRight()

        verify(mocks.sakService).hentSak(
            argThat<UUID> { it shouldBe sakId },
        )

        verify(mocks.tilbakekrevingsbehandlingRepo).lagre(
            argThat {
                it shouldBe OpprettetTilbakekrevingsbehandlingHendelse(
                    // Denne blir generert av domenet.
                    hendelseId = it.hendelseId,
                    sakId = sakId,
                    // vi bruker tikkende-klokke
                    hendelsestidspunkt = it.hendelsestidspunkt,
                    versjon = Hendelsesversjon(value = 2),
                    // Denne blir generert av domenet.
                    id = it.id,
                    opprettetAv = opprettetAv,
                    kravgrunnlagPåSakHendelseId = kravgrunnlag.hendelseId,
                )
            },
            argThat {
                it shouldBe defaultHendelseMetadata(
                    correlationId = correlationId,
                    brukerroller = brukerroller,
                )
            },
            anyOrNull(),
        )
        verify(mocks.sakStatistikkService).vurderKode6ForTilbakekreving(
            eq(sakMedKravgrunnlag),
            eq(sakMedKravgrunnlag.uteståendeKravgrunnlag),
        )
        verify(mocks.sakStatistikkService).lagre(
            hendelse = any(),
            vurdering = eq(vurdering),
            sessionContext = anyOrNull(),
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `kan ikke opprette tilbakekrevingsbehandling for sak med bare avslagsvedtak`() {
        val clock = TikkendeKlokke(fixedClockAt(1.februar(2021)))
        val (sakMedAvslag, _) = vedtakSøknadsbehandlingIverksattAvslagUtenBeregning(clock = clock)
        sakMedAvslag.vedtakListe.all { it is Avslagsvedtak } shouldBe true

        val mocks = mockedServices(
            tilgangstyringService = mock {
                on { assertHarTilgangTilSak(any()) } doReturn Unit.right()
            },
            sakService = mock {
                on { hentSak(any<UUID>()) } doReturn sakMedAvslag.right()
            },
            clock = clock,
        )

        mocks.service().opprett(
            command = OpprettTilbakekrevingsbehandlingCommand(
                sakId = sakMedAvslag.id,
                opprettetAv = saksbehandler,
                correlationId = correlationId(),
                brukerroller = nonEmptyListOf(Brukerrolle.Saksbehandler),
                klientensSisteSaksversjon = sakMedAvslag.versjon,
                relatertId = sakMedAvslag.vedtakListe.single().id,
            ),
        ) shouldBe KunneIkkeOppretteTilbakekrevingsbehandling.ManglerVedtaksgrunnlag.left()

        verify(mocks.sakService).hentSak(argThat<UUID> { it shouldBe sakMedAvslag.id })
        mocks.verifyNoMoreInteractions()
    }

    private data class mockedServices(
        val tilbakekrevingsbehandlingRepo: TilbakekrevingsbehandlingRepo = mock(),
        val tilgangstyringService: TilgangstyringService = mock(),
        val clock: Clock = fixedClock,
        val sakService: SakService = mock(),
        val oppgaveService: OppgaveService = mock(),
        val personService: PersonService = mock(),
        val oppgaveHendelseRepo: OppgaveHendelseRepo = mock(),
        val sessionFactory: TestSessionFactory = TestSessionFactory(),
        val sakStatistikkService: SakStatistikkService = mock(),
    ) {
        fun service(): OpprettTilbakekrevingsbehandlingService =
            OpprettTilbakekrevingsbehandlingService(
                tilbakekrevingsbehandlingRepo = tilbakekrevingsbehandlingRepo,
                tilgangstyring = tilgangstyringService,
                sakService = sakService,
                clock = clock,
                sakStatistikkService = sakStatistikkService,
                sessionFactory = TestSessionFactory(),
            )

        fun verifyNoMoreInteractions() {
            verify(tilgangstyringService).assertHarTilgangTilSak(any())
            org.mockito.kotlin.verifyNoMoreInteractions(
                tilbakekrevingsbehandlingRepo,
                tilgangstyringService,
                sakService,
                sakStatistikkService,
            )
        }
    }
}
