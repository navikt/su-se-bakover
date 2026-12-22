package no.nav.su.se.bakover.domain.søknadsbehandling

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.revurdering.Omgjøringsgrunn
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak
import java.time.Clock

sealed interface Omgjøringssøknadsbehandling : Søknadsbehandling {

    fun oppdaterOmgjøringsårsakOgGrunn(
        omgjøringsårsak: Revurderingsårsak.Årsak,
        omgjøringsgrunnlag: Omgjøringsgrunn,
        saksbehandler: NavIdentBruker.Saksbehandler,
        clock: Clock,
    ): Either<KunneIkkeOppdatereOmgjøring, Omgjøringssøknadsbehandling> {
        if (this.omgjøringsårsak?.erOmgjøring() != true || !omgjøringsårsak.erOmgjøring()) {
            return KunneIkkeOppdatereOmgjøring.UgyldigOmgjøringsårsak.left()
        }
        val oppdaterHistorikk = søknadsbehandlingsHistorikk.leggTilNyHendelse(
            Søknadsbehandlingshendelse(
                tidspunkt = Tidspunkt.now(clock),
                saksbehandler = saksbehandler,
                handling = SøknadsbehandlingsHandling.OppdatertOmgjøringsårsakOgGrunn,
            ),
        )
        return when (this) {
            is BeregnetSøknadsbehandling.Avslag -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is BeregnetSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is VilkårsvurdertSøknadsbehandling.Avslag -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is VilkårsvurdertSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is VilkårsvurdertSøknadsbehandling.Uavklart -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is UnderkjentSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is UnderkjentSøknadsbehandling.Avslag.MedBeregning -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
            is UnderkjentSøknadsbehandling.Avslag.UtenBeregning -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )

            is SimulertSøknadsbehandling -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
                saksbehandler = saksbehandler,
                søknadsbehandlingsHistorikk = oppdaterHistorikk,
            )
        }.right()
    }
}

sealed interface KunneIkkeOppdatereOmgjøring {
    data object UgyldigOmgjøringsårsak : KunneIkkeOppdatereOmgjøring
}
