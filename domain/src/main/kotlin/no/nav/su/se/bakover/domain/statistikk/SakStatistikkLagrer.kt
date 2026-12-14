package no.nav.su.se.bakover.domain.statistikk

import behandling.domain.Stønadsbehandling
import no.nav.su.se.bakover.common.persistence.SessionContext

interface SakStatistikkLagrer {

    fun vurderKode6ForStønadsbehandling(
        behandling: Stønadsbehandling,
    ): Kode6Vurdering

    fun lagre(
        hendelse: StatistikkEvent.Behandling,
        vurdering: Kode6Vurdering,
        sessionContext: SessionContext?,
    )
}
