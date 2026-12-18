package no.nav.su.se.bakover.domain.sak

import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Behandlingssammendrag
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.SakInfoNy
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.persistence.SessionContext
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.revurdering.RevurderingId
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingId
import java.time.LocalDate
import java.util.UUID

interface SakRepo {
    fun hentSak(sakId: UUID): Sak?
    fun hentSak(sakId: UUID, sessionContext: SessionContext): Sak?
    fun låsSak(sakId: UUID, sessionContext: SessionContext)
    fun hentSak(fnr: Fnr, type: Sakstype): Sak?
    fun hentSak(saksnummer: Saksnummer): Sak?
    fun hentSakInfoForIdent(fnr: Fnr, sakstype: Sakstype, sessionContext: SessionContext? = null): SakInfo?
    fun hentSakInfo(sakId: UUID): SakInfo?
    fun hentSakInfoMedSaksnummer(saksnummer: Saksnummer): SakInfo?
    fun hentSakInfo(fnr: Fnr): List<SakInfo>
    fun hentSakInfoBulk(sakIder: List<UUID>): List<SakInfo>
    fun opprettSakForSøknad(sak: NySak)
    fun opprettSak(sak: SakInfoNy, sessionContext: SessionContext? = null)
    fun hentÅpneBehandlinger(): List<Behandlingssammendrag>
    fun hentFerdigeBehandlinger(): List<Behandlingssammendrag>
    fun hentSakIdSaksnummerOgFnrForAlleSakerNyesteFørst(): List<SakInfo>
    fun hentSaker(fnr: Fnr): List<Sak>

    fun hentSakForRevurdering(revurderingId: RevurderingId): Sak

    fun hentSakForRevurdering(revurderingId: RevurderingId, sessionContext: SessionContext): Sak
    fun hentSakForUtbetalingId(utbetalingId: UUID30, sessionContext: SessionContext? = null): Sak?
    fun hentSakforSøknadsbehandling(søknadsbehandlingId: SøknadsbehandlingId): Sak
    fun hentSakForSøknad(søknadId: UUID): Sak?
    fun hentSakForVedtak(vedtakId: UUID): Sak?
    fun oppdaterFødselsnummer(
        sakId: UUID,
        gammeltFnr: Fnr,
        nyttFnr: Fnr,
        endretAv: NavIdentBruker,
        endretTidspunkt: Tidspunkt,
        sessionContext: SessionContext? = null,
    )
    fun hentSakOpprettetEtter(fraOgMed: LocalDate, tilOgMed: LocalDate): List<Sak>
}
