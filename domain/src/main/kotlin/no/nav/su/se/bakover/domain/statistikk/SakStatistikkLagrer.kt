package no.nav.su.se.bakover.domain.statistikk

import behandling.domain.Stønadsbehandling
import no.nav.su.se.bakover.common.persistence.SessionContext

// TODO: SU STAT REFACTOR DEP
/**
 * Midlertidlig løsning. Servicelaget bør deles opp
 * for å skille ansvarsområder og redusere avhengigheter.
 */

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
