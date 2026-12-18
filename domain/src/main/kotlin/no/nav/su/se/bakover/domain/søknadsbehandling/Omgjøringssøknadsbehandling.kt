package no.nav.su.se.bakover.domain.søknadsbehandling

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.su.se.bakover.domain.revurdering.Omgjøringsgrunn
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak

sealed interface Omgjøringssøknadsbehandling : Søknadsbehandling {

    fun oppdaterOmgjøringsårsakOgGrunn(
        omgjøringsårsak: Revurderingsårsak.Årsak,
        omgjøringsgrunnlag: Omgjøringsgrunn,
    ): Either<KunneIkkeOppdatereOmgjøring, Omgjøringssøknadsbehandling> {
        if (this.omgjøringsårsak?.erOmgjøring() != true || !omgjøringsårsak.erOmgjøring()) {
            return KunneIkkeOppdatereOmgjøring.UgyldigOmgjøringsårsak.left()
        }
        return when (this) {
            is BeregnetSøknadsbehandling.Avslag -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is BeregnetSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is VilkårsvurdertSøknadsbehandling.Avslag -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is VilkårsvurdertSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is VilkårsvurdertSøknadsbehandling.Uavklart -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is UnderkjentSøknadsbehandling.Innvilget -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is UnderkjentSøknadsbehandling.Avslag.MedBeregning -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
            is UnderkjentSøknadsbehandling.Avslag.UtenBeregning -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )

            is SimulertSøknadsbehandling -> copy(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunn = omgjøringsgrunnlag,
            )
        }.right()
    }
}

sealed interface KunneIkkeOppdatereOmgjøring {
    data object UgyldigOmgjøringsårsak : KunneIkkeOppdatereOmgjøring
}
