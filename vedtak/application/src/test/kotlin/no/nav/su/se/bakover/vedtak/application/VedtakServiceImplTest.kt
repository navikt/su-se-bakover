package no.nav.su.se.bakover.vedtak.application

import arrow.core.right
import behandling.klage.domain.VurderingerTilKlage
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.klage.KlageRepo
import no.nav.su.se.bakover.domain.klage.VurdertKlage
import no.nav.su.se.bakover.domain.oppgave.OppgaveConfig
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.revurdering.Omgjøringsgrunn
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.sak.nySøknadsbehandling
import no.nav.su.se.bakover.domain.sak.oppdaterKlage
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkRepo
import no.nav.su.se.bakover.domain.statistikk.Kode6Vurdering
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkLagrer
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent
import no.nav.su.se.bakover.domain.søknadsbehandling.Omgjøringssøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingService
import no.nav.su.se.bakover.domain.vedtak.VedtakRepo
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.argShouldBe
import no.nav.su.se.bakover.test.bekreftetVurdertKlage
import no.nav.su.se.bakover.test.enUkeEtterFixedClock
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.test.oppgave.nyOppgaveHttpKallResponse
import no.nav.su.se.bakover.test.saksbehandler
import no.nav.su.se.bakover.test.saksnummer
import no.nav.su.se.bakover.test.vedtakRevurdering
import no.nav.su.se.bakover.test.vedtakSøknadsbehandlingIverksattAvslagUtenBeregning
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doNothing
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.time.Clock
import java.util.UUID

class VedtakServiceImplTest {

    @Test
    fun `dersom vedtak er Avslagsvedtak, vil man kunne starte en ny søknadsbehandling`() {
        val (sak, vedtak) = vedtakSøknadsbehandlingIverksattAvslagUtenBeregning()

        val sakService = mock<SakService> { on { hentSak(any<UUID>()) } doReturn sak.right() }
        val oppgaveService =
            mock<OppgaveService> { on { opprettOppgave(any()) } doReturn nyOppgaveHttpKallResponse().right() }
        val søknadsbehandlingService = mock<SøknadsbehandlingService> {
            doNothing().whenever(it).lagre(any(), any())
        }
        val sakStatistikkLagrer = mock<SakStatistikkLagrer> {
            on { vurderKode6ForStønadsbehandling(any()) } doReturn
                Kode6Vurdering(harKode6 = false)
        }
        val service = Services(
            sakService = sakService,
            oppgaveService = oppgaveService,
            søknadsbehandlingService = søknadsbehandlingService,
            sakStatistikkLagrer = sakStatistikkLagrer,
        )

        val actual =
            service.testableService().startNySøknadsbehandlingForAvslag(
                sak.id,
                vedtak.id,
                saksbehandler,
                cmd = NySøknadCommandOmgjøring(
                    Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK.name,
                    Omgjøringsgrunn.NYE_OPPLYSNINGER.name,
                ),
            ).getOrFail()

        verify(sakService).hentSak(argShouldBe(sak.id))
        verify(oppgaveService).opprettOppgave(
            argShouldBe(
                OppgaveConfig.Søknad(
                    journalpostId = vedtak.behandling.søknad.journalpostId,
                    saksnummer = saksnummer,
                    fnr = sak.fnr,
                    tilordnetRessurs = saksbehandler,
                    clock = enUkeEtterFixedClock,
                    sakstype = Sakstype.UFØRE,
                ),
            ),
        )
        verify(søknadsbehandlingService).lagre(argShouldBe(actual), any())
        verify(sakStatistikkLagrer).vurderKode6ForStønadsbehandling(
            argShouldBe(actual),
        )
        verify(sakStatistikkLagrer).lagre(
            argShouldBe(
                StatistikkEvent.Behandling.Søknad.OpprettetOmgjøring(
                    actual.shouldBeInstanceOf<Omgjøringssøknadsbehandling>(),
                    saksbehandler,
                    relatertId = vedtak.behandling.id.value,
                ),
            ),

            argShouldBe(Kode6Vurdering(harKode6 = false)),
            any(),
        )
        service.verifyNoMoreInteractions()
    }

    @Test
    fun `dersom vedtak ikke er Avslagsvedtak, får man feil`() {
        val (sak, vedtak) = vedtakRevurdering()

        val sakService = mock<SakService> { on { hentSak(any<UUID>()) } doReturn sak.right() }
        val service = Services(sakService = sakService)
        service.testableService().startNySøknadsbehandlingForAvslag(sak.id, vedtak.id, saksbehandler, cmd = NySøknadCommandOmgjøring(null, null)).shouldBeLeft()
        verify(sakService).hentSak(argShouldBe(sak.id))
        service.verifyNoMoreInteractions()
    }

    @Test
    fun `kan oppdatere omgjøringsgrunn uten å opprette ny oppgave`() {
        val (sakMedAvslag, vedtak) = vedtakSøknadsbehandlingIverksattAvslagUtenBeregning()
        val omgjøring = vedtak.behandling.opprettNySøknadsbehandling(
            nyOppgaveId = OppgaveId("omgjøringsoppgave"),
            saksbehandler = saksbehandler,
            clock = enUkeEtterFixedClock,
            omgjøringsårsak = Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK,
            omgjøringsgrunn = Omgjøringsgrunn.NYE_OPPLYSNINGER,
        ).getOrFail()
        val sak = sakMedAvslag.nySøknadsbehandling(omgjøring)

        val sakService = mock<SakService> { on { hentSak(any<UUID>(), any()) } doReturn sak.right() }
        val oppgaveService = mock<OppgaveService>()
        val søknadsbehandlingService = mock<SøknadsbehandlingService> {
            doNothing().whenever(it).lagre(any(), any())
        }
        val service = Services(
            sakService = sakService,
            oppgaveService = oppgaveService,
            søknadsbehandlingService = søknadsbehandlingService,
        )

        val actual = service.testableService().oppdaterOmgjøringsårsakOgGrunn(
            sakId = sak.id,
            behandlingId = omgjøring.id.value,
            saksbehandler = saksbehandler,
            cmd = NySøknadCommandOmgjøring(
                Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK.name,
                Omgjøringsgrunn.FEIL_LOVANVENDELSE.name,
            ),
        ).getOrFail()

        actual.omgjøringsgrunn shouldBe Omgjøringsgrunn.FEIL_LOVANVENDELSE
        actual.omgjøringsårsak shouldBe Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK
        actual.id shouldBe omgjøring.id
        actual.oppgaveId shouldBe omgjøring.oppgaveId

        verify(sakService).låsSak(argShouldBe(sak.id), any())
        verify(sakService).hentSak(argShouldBe(sak.id), any())
        verify(søknadsbehandlingService).lagre(argShouldBe(actual), any())
        verifyNoInteractions(oppgaveService)
        service.verifyNoMoreInteractions()
    }

    @Test
    fun `kan endre omgjøring av eget tiltak til omgjøring etter klage`() {
        val (sakMedAvslag, vedtak) = vedtakSøknadsbehandlingIverksattAvslagUtenBeregning()
        val (sakMedKlage, bekreftetKlage) = bekreftetVurdertKlage(
            sakId = sakMedAvslag.id,
            sakMedVedtak = sakMedAvslag,
            vedtakId = vedtak.id,
            vedtaksvurdering = VurderingerTilKlage.Vedtaksvurdering.createOmgjør(
                årsak = VurderingerTilKlage.Vedtaksvurdering.Årsak.FEIL_LOVANVENDELSE,
                begrunnelse = "begrunnelse",
                erDelvisOmgjøring = false,
            ),
        )
        val ferdigstiltKlage = (bekreftetKlage as VurdertKlage.BekreftetBehandlesIVedtaksinstans)
            .ferdigstillOmgjøring(saksbehandler, Tidspunkt.now(enUkeEtterFixedClock))
            .getOrFail()
        val omgjøring = vedtak.behandling.opprettNySøknadsbehandling(
            nyOppgaveId = OppgaveId("omgjøringsoppgave"),
            saksbehandler = saksbehandler,
            clock = enUkeEtterFixedClock,
            omgjøringsårsak = Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK,
            omgjøringsgrunn = Omgjøringsgrunn.FEIL_LOVANVENDELSE,
        ).getOrFail()
        val sak = sakMedKlage.oppdaterKlage(ferdigstiltKlage).nySøknadsbehandling(omgjøring)

        val sakService = mock<SakService> { on { hentSak(any<UUID>(), any()) } doReturn sak.right() }
        val oppgaveService = mock<OppgaveService>()
        val klageRepo = mock<KlageRepo>()
        val søknadsbehandlingService = mock<SøknadsbehandlingService> {
            doNothing().whenever(it).lagre(any(), any())
        }
        val service = Services(
            sakService = sakService,
            oppgaveService = oppgaveService,
            søknadsbehandlingService = søknadsbehandlingService,
            klageRepo = klageRepo,
        )

        val actual = service.testableService().oppdaterOmgjøringsårsakOgGrunn(
            sakId = sak.id,
            behandlingId = omgjøring.id.value,
            saksbehandler = saksbehandler,
            cmd = NySøknadCommandOmgjøring(
                omgjøringsårsak = Revurderingsårsak.Årsak.OMGJØRING_KLAGE.name,
                omgjøringsgrunn = Omgjøringsgrunn.FEIL_LOVANVENDELSE.name,
                klageId = ferdigstiltKlage.id.value.toString(),
            ),
        ).getOrFail()

        actual.omgjøringsårsak shouldBe Revurderingsårsak.Årsak.OMGJØRING_KLAGE
        actual.omgjøringsgrunn shouldBe Omgjøringsgrunn.FEIL_LOVANVENDELSE
        actual.id shouldBe omgjøring.id
        actual.oppgaveId shouldBe omgjøring.oppgaveId

        verify(sakService).låsSak(argShouldBe(sak.id), any())
        verify(sakService).hentSak(argShouldBe(sak.id), any())
        verify(søknadsbehandlingService).lagre(argShouldBe(actual), any())
        verify(klageRepo).knyttMotOmgjøring(
            klageId = argShouldBe(ferdigstiltKlage.id),
            behandlingId = argShouldBe(omgjøring.id.value),
            sessionContext = any(),
            forventetBehandlingId = eq(null),
            validerEksisterendeKobling = eq(true),
        )
        verifyNoMoreInteractions(klageRepo)
        verifyNoInteractions(oppgaveService)
        service.verifyNoMoreInteractions()
    }

    @Test
    fun `kan endre omgjøring etter klage til omgjøring av eget tiltak`() {
        val (sakMedAvslag, vedtak) = vedtakSøknadsbehandlingIverksattAvslagUtenBeregning()
        val (sakMedKlage, bekreftetKlage) = bekreftetVurdertKlage(
            sakId = sakMedAvslag.id,
            sakMedVedtak = sakMedAvslag,
            vedtakId = vedtak.id,
            vedtaksvurdering = VurderingerTilKlage.Vedtaksvurdering.createOmgjør(
                årsak = VurderingerTilKlage.Vedtaksvurdering.Årsak.FEIL_LOVANVENDELSE,
                begrunnelse = "begrunnelse",
                erDelvisOmgjøring = false,
            ),
        )
        val omgjøring = vedtak.behandling.opprettNySøknadsbehandling(
            nyOppgaveId = OppgaveId("omgjøringsoppgave"),
            saksbehandler = saksbehandler,
            clock = enUkeEtterFixedClock,
            omgjøringsårsak = Revurderingsårsak.Årsak.OMGJØRING_KLAGE,
            omgjøringsgrunn = Omgjøringsgrunn.FEIL_LOVANVENDELSE,
        ).getOrFail()

        val ferdigstiltKlage = (bekreftetKlage as VurdertKlage.BekreftetBehandlesIVedtaksinstans)
            .ferdigstillOmgjøring(saksbehandler, Tidspunkt.now(enUkeEtterFixedClock))
            .getOrFail()
            .copy(behandlingId = omgjøring.id.value)

        val sak = sakMedKlage.oppdaterKlage(ferdigstiltKlage).nySøknadsbehandling(omgjøring)

        val sakService = mock<SakService> { on { hentSak(any<UUID>(), any()) } doReturn sak.right() }
        val oppgaveService = mock<OppgaveService>()
        val klageRepo = mock<KlageRepo>()
        val søknadsbehandlingService = mock<SøknadsbehandlingService> {
            doNothing().whenever(it).lagre(any(), any())
        }
        val service = Services(
            sakService = sakService,
            oppgaveService = oppgaveService,
            søknadsbehandlingService = søknadsbehandlingService,
            klageRepo = klageRepo,
        )

        val actual = service.testableService().oppdaterOmgjøringsårsakOgGrunn(
            sakId = sak.id,
            behandlingId = omgjøring.id.value,
            saksbehandler = saksbehandler,
            cmd = NySøknadCommandOmgjøring(
                omgjøringsårsak = Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK.name,
                omgjøringsgrunn = Omgjøringsgrunn.FEIL_LOVANVENDELSE.name,
                klageId = null,
            ),
        ).getOrFail()

        actual.omgjøringsårsak shouldBe Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK
        actual.omgjøringsgrunn shouldBe Omgjøringsgrunn.FEIL_LOVANVENDELSE
        actual.id shouldBe omgjøring.id
        actual.oppgaveId shouldBe omgjøring.oppgaveId

        verify(sakService).låsSak(argShouldBe(sak.id), any())
        verify(sakService).hentSak(argShouldBe(sak.id), any())
        verify(søknadsbehandlingService).lagre(argShouldBe(actual), any())
        verify(klageRepo).fjernKoblingMotOmgjøring(
            klageId = argShouldBe(ferdigstiltKlage.id),
            behandlingId = argShouldBe(omgjøring.id.value),
            sessionContext = any(),
        )
        verifyNoMoreInteractions(klageRepo)
        verifyNoInteractions(oppgaveService)
        service.verifyNoMoreInteractions()
    }

    private data class Services(
        private val vedtakRepo: VedtakRepo = mock(),
        private val sakService: SakService = mock(),
        private val oppgaveService: OppgaveService = mock(),
        private val søknadsbehandlingService: SøknadsbehandlingService = mock(),
        private val clock: Clock = enUkeEtterFixedClock,
        private val klageRepo: KlageRepo = mock(),
        private val sessionFactory: SessionFactory = TestSessionFactory(),
        private val sakStatistikkLagrer: SakStatistikkLagrer = mock(),
    ) {
        fun testableService() = VedtakServiceImpl(
            vedtakRepo = vedtakRepo,
            sakService = sakService,
            oppgaveService = oppgaveService,
            søknadsbehandlingService = søknadsbehandlingService,
            clock = clock,
            klageRepo = klageRepo,
            sessionFactory = sessionFactory,
            sakStatistikkLagrer = sakStatistikkLagrer,
        )

        fun verifyNoMoreInteractions() {
            verifyNoMoreInteractions(vedtakRepo)
            verifyNoMoreInteractions(sakService)
            verifyNoMoreInteractions(oppgaveService)
            verifyNoMoreInteractions(sakStatistikkLagrer)
        }
    }
}
