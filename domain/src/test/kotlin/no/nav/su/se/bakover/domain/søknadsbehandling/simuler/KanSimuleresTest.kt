import arrow.core.right
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.su.se.bakover.domain.søknadsbehandling.BeregnetSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.simuler.KunneIkkeSimulereBehandling
import no.nav.su.se.bakover.test.beregnetSøknadsbehandlingInnvilget
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.saksbehandler
import no.nav.su.se.bakover.test.simulering.simuleringFeilutbetaling
import no.nav.su.se.bakover.test.simulertSøknadsbehandling
import no.nav.su.se.bakover.test.søknadsbehandlingUnderkjentInnvilget
import org.junit.jupiter.api.Test

class KanSimuleresTest {
    @Test
    fun `kan ikke simulere søknadsbehandling med feilutbetalinger`() {
        val (_, søknadsbehandling) = simulertSøknadsbehandling()
        søknadsbehandling.simuler(
            saksbehandler = saksbehandler,
            clock = fixedClock,
            simuler = { _, _ ->
                simuleringFeilutbetaling(
                    søknadsbehandling.beregning
                        .getMånedsberegninger().first().periode,
                ).right()
            },
        ).shouldBeLeft()
            .shouldBeInstanceOf<KunneIkkeSimulereBehandling.Feilutbetalinger>()
    }

    @Test
    fun `kan ikke simulere underkjent søknadsbehandling med feilutbetalinger`() {
        val (_, søknadsbehandling) = søknadsbehandlingUnderkjentInnvilget()
        søknadsbehandling.simuler(
            saksbehandler = saksbehandler,
            clock = fixedClock,
            simuler = { _, _ ->
                simuleringFeilutbetaling(
                    søknadsbehandling.beregning
                        .getMånedsberegninger().first().periode,
                ).right()
            },
        ).shouldBeLeft()
            .shouldBeInstanceOf<KunneIkkeSimulereBehandling.Feilutbetalinger>()
    }

    @Test
    fun `kan ikke simulere beregnet søknadsbehandling med feilutbetalinger`() {
        val (_, søknadsbehandling) = beregnetSøknadsbehandlingInnvilget()
        søknadsbehandling.shouldBeInstanceOf<BeregnetSøknadsbehandling.Innvilget>()
        søknadsbehandling.simuler(
            saksbehandler = saksbehandler,
            clock = fixedClock,
            simuler = { _, _ ->
                simuleringFeilutbetaling(
                    søknadsbehandling.beregning
                        .getMånedsberegninger().first().periode,
                ).right()
            },
        ).shouldBeLeft()
            .shouldBeInstanceOf<KunneIkkeSimulereBehandling.Feilutbetalinger>()
    }
}
