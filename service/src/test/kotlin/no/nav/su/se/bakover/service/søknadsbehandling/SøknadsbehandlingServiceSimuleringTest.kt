package no.nav.su.se.bakover.service.søknadsbehandling

import arrow.core.left
import arrow.core.right
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.domain.søknadsbehandling.SimulertSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingId
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingService
import no.nav.su.se.bakover.domain.søknadsbehandling.simuler.KunneIkkeSimulereBehandling
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.beregnetSøknadsbehandlingUføre
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.test.nySakUføre
import no.nav.su.se.bakover.test.saksbehandler
import no.nav.su.se.bakover.test.shouldBeType
import no.nav.su.se.bakover.test.utbetaling.kvittering
import no.nav.su.se.bakover.test.utbetaling.nyUtbetalingSimulert
import no.nav.su.se.bakover.test.utbetaling.oversendtUtbetalingUtenKvittering
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.simulering.SimuleringFeilet
import økonomi.domain.utbetaling.Utbetalinger

internal class SøknadsbehandlingServiceSimuleringTest {

    @Test
    fun `kvitteringsfeil blokkerer simulering og lagring av søknadsbehandling`() {
        val utbetaling = oversendtUtbetalingUtenKvittering()
        listOf(
            utbetaling to Utbetalinger.Kvitteringsfeil.AvventerKvittering,
            utbetaling.toKvittertUtbetaling(
                kvittering(Kvittering.Utbetalingsstatus.FEIL),
            ) to Utbetalinger.Kvitteringsfeil.Feilkvittering,
        ).forEach { (tidligereUtbetaling, forventetFeil) ->
            val (sak, beregnet) = beregnetSøknadsbehandlingUføre()
            val mocks = SøknadsbehandlingServiceAndMocks(
                sakService = mock {
                    on { hentSakForSøknadsbehandling(any()) } doReturn sak.copy(
                        utbetalinger = Utbetalinger(tidligereUtbetaling),
                    )
                },
                utbetalingService = mock(),
                søknadsbehandlingRepo = mock(),
            )

            mocks.søknadsbehandlingService.simuler(
                SøknadsbehandlingService.SimulerRequest(beregnet.id, saksbehandler),
            ) shouldBe KunneIkkeSimulereBehandling.KunneIkkeSimulere(
                SimuleringFeilet.Utbetalingskvittering(forventetFeil),
            ).left()
            verifyNoInteractions(mocks.utbetalingService, mocks.søknadsbehandlingRepo)
        }
    }

    @Test
    fun `historisk opphør uten godkjent kvittering blokkerer simulering`() {
        val (sak, beregnet) = beregnetSøknadsbehandlingUføre()
        val kvitteringsfeil = Utbetalinger.Kvitteringsfeil.AvventerKvittering
        val mocks = SøknadsbehandlingServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknadsbehandling(beregnet.id) } doReturn sak
            },
            historiskOpphørForSimulering = mock {
                on { hentSisteOpphørslinjeMedOkKvittering(sak.id) } doReturn kvitteringsfeil.left()
            },
        )

        mocks.søknadsbehandlingService.simuler(
            SøknadsbehandlingService.SimulerRequest(beregnet.id, saksbehandler),
        ) shouldBe KunneIkkeSimulereBehandling.KunneIkkeSimulere(
            SimuleringFeilet.Utbetalingskvittering(kvitteringsfeil),
        ).left()
        verifyNoInteractions(mocks.utbetalingService, mocks.søknadsbehandlingRepo)
    }

    @Test
    fun `simuler behandling`() {
        val (sak, beregnet) = beregnetSøknadsbehandlingUføre()

        SøknadsbehandlingServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknadsbehandling(any()) } doReturn sak
            },
            utbetalingService = mock {
                on { simulerUtbetaling(any()) } doReturn nyUtbetalingSimulert(
                    sakOgBehandling = sak to beregnet,
                    beregning = beregnet.beregning,
                    clock = fixedClock,
                ).right()
            },
            søknadsbehandlingRepo = mock {
                on { defaultTransactionContext() } doReturn TestSessionFactory.transactionContext
            },
        ).also {
            val response = it.søknadsbehandlingService.simuler(
                SøknadsbehandlingService.SimulerRequest(
                    behandlingId = beregnet.id,
                    saksbehandler = saksbehandler,
                ),
            ).getOrFail()

            response.shouldBeType<SimulertSøknadsbehandling>()

            verify(it.sakService).hentSakForSøknadsbehandling(beregnet.id)
            verify(it.utbetalingService).simulerUtbetaling(
                utbetalingForSimulering = any(),
            )
            verify(it.søknadsbehandlingRepo).lagre(response)
        }
    }

    @Test
    fun `simuler behandling gir feilmelding hvis vi ikke finner behandling`() {
        SøknadsbehandlingServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknadsbehandling(any()) } doReturn nySakUføre().first
            },
        ).also {
            val behandlingId = SøknadsbehandlingId.generer()
            shouldThrowWithMessage<IllegalArgumentException>("Fant ikke Søknadsbehandling med id $behandlingId") {
                it.søknadsbehandlingService.simuler(
                    SøknadsbehandlingService.SimulerRequest(behandlingId, saksbehandler),
                )
            }

            verify(it.sakService).hentSakForSøknadsbehandling(any())
            it.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `simuler behandling gir feilmelding hvis simulering ikke går bra`() {
        val (sak, beregnet) = beregnetSøknadsbehandlingUføre()

        SøknadsbehandlingServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknadsbehandling(any()) } doReturn sak
            },
            utbetalingService = mock {
                on { simulerUtbetaling(any()) } doReturn SimuleringFeilet.TekniskFeil.left()
            },
        ).also {
            val response = it.søknadsbehandlingService.simuler(
                SøknadsbehandlingService.SimulerRequest(beregnet.id, saksbehandler),
            )

            response shouldBe KunneIkkeSimulereBehandling.KunneIkkeSimulere(
                SimuleringFeilet.TekniskFeil,
            ).left()

            verify(it.sakService).hentSakForSøknadsbehandling(argThat { it shouldBe beregnet.id })

            verify(it.utbetalingService).simulerUtbetaling(
                utbetalingForSimulering = any(),
            )
            it.verifyNoMoreInteractions()
        }
    }
}
