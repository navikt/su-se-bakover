package no.nav.su.se.bakover.vedtak.application

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import behandling.klage.domain.KlageId
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.common.persistence.SessionContext
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.klage.KlageRepo
import no.nav.su.se.bakover.domain.klage.relatertId.FantIkkeRelatertKlageId
import no.nav.su.se.bakover.domain.klage.relatertId.finnRelatertIdForOmgjøring
import no.nav.su.se.bakover.domain.klage.relatertId.tilknyttetBehandlingId
import no.nav.su.se.bakover.domain.oppgave.OppgaveConfig
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.regulering.ReguleringId
import no.nav.su.se.bakover.domain.revurdering.RevurderingId
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkLagrer
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent
import no.nav.su.se.bakover.domain.søknadsbehandling.Omgjøringssøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.Søknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingService
import no.nav.su.se.bakover.domain.vedtak.Avslagsvedtak
import no.nav.su.se.bakover.domain.vedtak.InnvilgetForMåned
import no.nav.su.se.bakover.domain.vedtak.SakMedVedtakForFrikort
import no.nav.su.se.bakover.domain.vedtak.SakerMedVedtakForFrikort
import no.nav.su.se.bakover.domain.vedtak.VedtakForFrikort
import no.nav.su.se.bakover.domain.vedtak.VedtakInnvilgetRegulering
import no.nav.su.se.bakover.domain.vedtak.VedtakRepo
import no.nav.su.se.bakover.domain.vedtak.VedtaksammendragForSak
import no.nav.su.se.bakover.domain.vedtak.innvilgetForMåned
import no.nav.su.se.bakover.domain.vedtak.innvilgetFraOgMedMåned
import org.slf4j.LoggerFactory
import vedtak.domain.KunneIkkeStarteNySøknadsbehandling
import vedtak.domain.Vedtak
import vedtak.domain.VedtakSomKanRevurderes
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

class VedtakServiceImpl(
    private val vedtakRepo: VedtakRepo,
    private val sakService: SakService,
    private val oppgaveService: OppgaveService,
    private val søknadsbehandlingService: SøknadsbehandlingService,
    private val klageRepo: KlageRepo,
    private val clock: Clock,
    private val sessionFactory: SessionFactory,
    private val sakStatistikkLagrer: SakStatistikkLagrer,
) : VedtakService {

    private val log = LoggerFactory.getLogger(this::class.java)

    override fun lagre(vedtak: Vedtak) {
        return vedtakRepo.lagre(vedtak)
    }

    override fun lagreITransaksjon(vedtak: Vedtak, tx: TransactionContext) {
        return vedtakRepo.lagreITransaksjon(vedtak, tx)
    }

    override fun hentForVedtakId(vedtakId: UUID): Vedtak? {
        return vedtakRepo.hentVedtakForId(vedtakId)
    }

    override fun hentForRevurderingId(revurderingId: RevurderingId): Vedtak? {
        return vedtakRepo.hentForRevurderingId(revurderingId)
    }

    override fun hentForReguleringId(reguleringId: ReguleringId): VedtakInnvilgetRegulering? {
        return vedtakRepo.hentForReguleringId(reguleringId)
    }

    override fun hentJournalpostId(vedtakId: UUID): JournalpostId? {
        return vedtakRepo.hentJournalpostId(vedtakId)
    }

    override fun hentInnvilgetFnrForMåned(måned: Måned): InnvilgetForMåned {
        return vedtakRepo.hentForMåned(måned).innvilgetForMåned(måned)
    }

    override fun hentAlleSakerMedInnvilgetVedtak(): SakerMedVedtakForFrikort {
        val vedtakPerSak = vedtakRepo.hentAlleInnvilgelserOgOpphør()

        val vedtakForFrikort = vedtakPerSak.groupBy { it.fødselsnummer }.mapValues {
            // Kan være to saker for et fødselsnummer hvis bruker har hatt både uføre og alder
            val vedtakPåTversAvYtelser = it.value.flatMap {
                it.vedtak.map {
                    VedtakForFrikort(
                        fraOgMed = it.periode.fraOgMed,
                        tilOgMed = it.periode.tilOgMed,
                        type = it.vedtakstype.name,
                        sakstype = it.sakstype.value,
                        opprettet = it.opprettet.toLocalDateTime(zoneIdOslo),
                    )
                }
            }.sortedBy { it.opprettet }
            SakMedVedtakForFrikort(
                fnr = it.key.toString(),
                vedtak = vedtakPåTversAvYtelser,
            )
        }.values.toList()

        return SakerMedVedtakForFrikort(
            saker = vedtakForFrikort,
        )
    }

    override fun hentInnvilgetFnrFraOgMedMåned(måned: Måned, inkluderEps: Boolean): List<Fnr> {
        return if (inkluderEps) {
            vedtakRepo.hentForFraOgMedMånedInklEps(måned).innvilgetFraOgMedMåned(måned)
        } else {
            vedtakRepo.hentForFraOgMedMånedEksEps(måned).innvilgetFraOgMedMåned(måned)
        }
    }

    override fun hentForUtbetaling(utbetalingId: UUID30, sessionContext: SessionContext?): VedtakSomKanRevurderes? {
        return vedtakRepo.hentForUtbetaling(utbetalingId, sessionContext)
    }

    override fun hentForBrukerFødselsnumreOgFraOgMedMåned(
        fødselsnumre: List<Fnr>,
        fraOgMed: Måned,
    ): List<VedtaksammendragForSak> {
        return vedtakRepo.hentForBrukerFødselsnumreOgFraOgMedMåned(fødselsnumre, fraOgMed)
    }

    override fun hentForEpsFødselsnumreOgFraOgMedMåned(
        fnr: List<Fnr>,
        fraOgMedEllerSenere: Måned,
    ): List<VedtaksammendragForSak> {
        return vedtakRepo.hentForEpsFødselsnumreOgFraOgMedMåned(fnr, fraOgMedEllerSenere)
    }

    override fun hentSøknadsbehandlingsvedtakFraOgMed(fraOgMed: LocalDate): List<UUID> {
        return vedtakRepo.hentSøknadsbehandlingsvedtakFraOgMed(fraOgMed)
    }

    override fun startNySøknadsbehandlingForAvslag(
        sakId: UUID,
        vedtakId: UUID,
        saksbehandler: NavIdentBruker.Saksbehandler,
        cmd: NySøknadCommandOmgjøring,
    ): Either<KunneIkkeStarteNySøknadsbehandling, Søknadsbehandling> {
        val sak = sakService.hentSak(sakId).getOrElse {
            return KunneIkkeStarteNySøknadsbehandling.FantIkkeSak.left()
        }

        val vedtak = sak.vedtakListe.find { it.id == vedtakId }.let {
            it ?: return KunneIkkeStarteNySøknadsbehandling.FantIkkeVedtak.left()
            it as? Avslagsvedtak ?: return KunneIkkeStarteNySøknadsbehandling.VedtakErIkkeAvslag.left()
        }

        if (sak.harÅpenSøknadsbehandling()) {
            return KunneIkkeStarteNySøknadsbehandling.ÅpenBehandlingFinnes.left()
        }

        val omgjøringsårsak = cmd.omgjøringsårsakHent.getOrElse {
            log.warn("Ugyldig revurderingsårsak for vedtak $vedtakId var ${cmd.omgjøringsårsak}. Saksnummer: ${sak.saksnummer}")
            return KunneIkkeStarteNySøknadsbehandling.UgyldigRevurderingsÅrsak.left()
        }
        val omgjøringsgrunn = cmd.omgjøringsgrunnHent.getOrElse {
            log.warn("Ugyldig omgjøingsgrunn for vedtak $vedtakId var ${cmd.omgjøringsgrunn}. Saksnummer: ${sak.saksnummer}")
            return KunneIkkeStarteNySøknadsbehandling.MåHaGyldingOmgjøringsgrunn.left()
        }

        val relatertId = if (omgjøringsårsak == Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK) {
            // Finnes ingen klage å knytte mot hvis det er etter eget tiltak
            vedtak.behandling.id
        } else {
            // Antar her at man kun skal omgjøre lokalt ved opprettelse på avslag, se Sak.kanOppretteRevurdering for andre muligheter
            val klageId = cmd.klageId?.let {
                runCatching { UUID.fromString(it) }.getOrNull()
            } ?: return KunneIkkeStarteNySøknadsbehandling.KlageUgyldigUUID.left()
            val klage = klageRepo.hentKlage(KlageId(klageId))
                ?: return KunneIkkeStarteNySøknadsbehandling.KlageMåFinnesForKnytning.left()

            klage.finnRelatertIdForOmgjøring(omgjøringsårsak, sakId = sakId, cmd.omgjøringsgrunn).getOrElse {
                return when (it) {
                    FantIkkeRelatertKlageId.IngenAvsluttedeKlageHendelserFraKA -> KunneIkkeStarteNySøknadsbehandling.IngenAvsluttedeKlageHendelserFraKA.left()
                    FantIkkeRelatertKlageId.IngenKlageHendelserFraKA -> KunneIkkeStarteNySøknadsbehandling.IngenKlageHendelserFraKA.left()
                    FantIkkeRelatertKlageId.IngenTrygderettenAvsluttetHendelser -> KunneIkkeStarteNySøknadsbehandling.IngenTrygderettenAvsluttetHendelser.left()
                    FantIkkeRelatertKlageId.KlageErAlleredeKnyttetTilBehandling -> KunneIkkeStarteNySøknadsbehandling.KlageErAlleredeKnyttetTilBehandling.left()
                    FantIkkeRelatertKlageId.KlageErIkkeFerdigstilt -> KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstilt.left()
                    FantIkkeRelatertKlageId.KlageErIkkeFerdigstiltOmgjortKlage -> KunneIkkeStarteNySøknadsbehandling.KlageErIkkeFerdigstiltOmgjortKlage.left()
                    FantIkkeRelatertKlageId.KlageErIkkeOversendt -> KunneIkkeStarteNySøknadsbehandling.KlageErIkkeOversendt.left()
                    FantIkkeRelatertKlageId.KlageMåFinnesForKnytning -> KunneIkkeStarteNySøknadsbehandling.KlageMåFinnesForKnytning.left()
                    FantIkkeRelatertKlageId.KlageUgyldigUUID -> KunneIkkeStarteNySøknadsbehandling.KlageUgyldigUUID.left()
                    FantIkkeRelatertKlageId.MåhaOmgjøringsgrunn -> KunneIkkeStarteNySøknadsbehandling.MåhaOmgjøringsgrunn.left()
                    FantIkkeRelatertKlageId.UlikOmgjøringsgrunn -> KunneIkkeStarteNySøknadsbehandling.UlikOmgjøringsgrunn.left()
                    is FantIkkeRelatertKlageId.UgyldigRevurderingsårsak -> {
                        when (it.feil) {
                            Revurderingsårsak.UgyldigRevurderingsårsak.UgyldigBegrunnelse -> KunneIkkeStarteNySøknadsbehandling.UgyldigBegrunnelseRevurderingsÅrsak.left()
                            Revurderingsårsak.UgyldigRevurderingsårsak.UgyldigÅrsak -> KunneIkkeStarteNySøknadsbehandling.UgyldigÅrsakRevurderingsÅrsak.left()
                        }
                    }
                }
            }
        }

        return vedtak.behandling.opprettNySøknadsbehandling(
            nyOppgaveId = oppgaveService.opprettOppgave(
                OppgaveConfig.Søknad(
                    fnr = sak.fnr,
                    tilordnetRessurs = saksbehandler,
                    journalpostId = vedtak.behandling.søknad.journalpostId,
                    saksnummer = sak.saksnummer,
                    clock = clock,
                    sakstype = sak.type,
                ),
            ).getOrElse { return KunneIkkeStarteNySøknadsbehandling.FeilVedOpprettelseAvOppgave.left() }.oppgaveId,
            saksbehandler = saksbehandler,
            clock = clock,
            omgjøringsårsak = omgjøringsårsak,
            omgjøringsgrunn = omgjøringsgrunn,
        ).map { søknadsbehandling ->
            val kode6Vurdering =
                sakStatistikkLagrer.vurderKode6ForStønadsbehandling(
                    søknadsbehandling,
                )
            sessionFactory.withTransactionContext { tx ->
                søknadsbehandlingService.lagre(søknadsbehandling, tx)
                when (relatertId) {
                    is KlageId -> {
                        klageRepo.knyttMotOmgjøring(relatertId, søknadsbehandling.id.value, tx)
                    }
                }
                val sakStatistikkEvent = StatistikkEvent.Behandling.Søknad.OpprettetOmgjøring(
                    søknadsbehandling,
                    saksbehandler,
                    relatertId = vedtak.behandling.id.value,
                )
                sakStatistikkLagrer.lagre(
                    sakStatistikkEvent,
                    kode6Vurdering,
                    tx,
                )
            }
            søknadsbehandling
        }.mapLeft {
            KunneIkkeStarteNySøknadsbehandling.FeilVedOpprettelseAvSøknadsbehandling(it)
        }
    }

    private fun oppdaterKlageKobling(
        eksisterendeKlageId: KlageId?,
        nyKlageId: KlageId?,
        forventetBehandlingId: UUID?,
        behandlingId: UUID,
        sessionContext: SessionContext,
    ) {
        if (eksisterendeKlageId == nyKlageId) {
            return
        }
        eksisterendeKlageId?.let {
            klageRepo.fjernKoblingMotOmgjøring(
                klageId = it,
                behandlingId = behandlingId,
                sessionContext = sessionContext,
            )
        }
        nyKlageId?.let {
            klageRepo.knyttMotOmgjøring(
                klageId = it,
                behandlingId = behandlingId,
                sessionContext = sessionContext,
                forventetBehandlingId = forventetBehandlingId,
                validerEksisterendeKobling = true,
            )
        }
    }

    override fun oppdaterOmgjøringsårsakOgGrunn(
        sakId: UUID,
        behandlingId: UUID,
        saksbehandler: NavIdentBruker.Saksbehandler,
        cmd: NySøknadCommandOmgjøring,
    ): Either<KunneIkkeOppdatereOmgjøringsbehandling, Søknadsbehandling> {
        return sessionFactory.withTransactionContext { tx ->
            sakService.låsSak(sakId, tx)

            val sak = sakService.hentSak(sakId, tx).getOrElse {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.FantIkkeSak.left()
            }

            val behandling = sak.søknadsbehandlinger.find {
                it.id.value == behandlingId
            } ?: return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.FantIkkeBehandling.left()

            if (!behandling.erÅpen()) {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.BehandlingErIkkeÅpen.left()
            }

            if (behandling.omgjøringsårsak?.erOmgjøring() != true) {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.BehandlingErIkkeOmgjøring.left()
            }
            if (behandling !is Omgjøringssøknadsbehandling) {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.BehandlingKanIkkeRedigeres.left()
            }
            val omgjøringsårsak = cmd.omgjøringsårsakHent.getOrElse {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.UgyldigOmgjøringsårsak.left()
            }

            val omgjøringsgrunn = cmd.omgjøringsgrunnHent.getOrElse {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.MåHaGyldigOmgjøringsgrunn.left()
            }
            val oppdatertBehandling = behandling.oppdaterOmgjøringsårsakOgGrunn(
                omgjøringsårsak = omgjøringsårsak,
                omgjøringsgrunnlag = omgjøringsgrunn,
                saksbehandler = saksbehandler,
                clock = clock,
            ).getOrElse {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.UgyldigOmgjøringsårsak.left()
            }
            val nyKlageId = validerKlageKobling(
                sak = sak,
                sakId = sakId,
                behandlingId = behandlingId,
                omgjøringsårsak = omgjøringsårsak,
                cmd = cmd,
            ).getOrElse {
                return@withTransactionContext it.left()
            }

            val eksisterendeKlager = sak.finnKlagerForOmgjøring(behandlingId)
            if (eksisterendeKlager.size > 1) {
                return@withTransactionContext KunneIkkeOppdatereOmgjøringsbehandling.FlereKlagerKnyttetTilBehandling.left()
            }

            søknadsbehandlingService.lagre(
                oppdatertBehandling,
                tx,
            )
            oppdaterKlageKobling(
                eksisterendeKlageId = eksisterendeKlager.singleOrNull()?.id,
                nyKlageId = nyKlageId,
                forventetBehandlingId = sak.klager
                    .find { it.id == nyKlageId }
                    ?.tilknyttetBehandlingId(),
                behandlingId = behandlingId,
                sessionContext = tx,
            )
            oppdatertBehandling.right()
        }
    }

    private fun validerKlageKobling(
        sak: Sak,
        sakId: UUID,
        behandlingId: UUID,
        omgjøringsårsak: Revurderingsårsak.Årsak,
        cmd: NySøknadCommandOmgjøring,
    ): Either<KunneIkkeOppdatereOmgjøringsbehandling, KlageId?> {
        if (omgjøringsårsak == Revurderingsårsak.Årsak.OMGJØRING_EGET_TILTAK) {
            return Either.Right(null)
        }
        val klageId = cmd.klageId?.let {
            runCatching { UUID.fromString(it) }.getOrNull()
        } ?: return KunneIkkeOppdatereOmgjøringsbehandling.UgyldigKlagekobling(
            FantIkkeRelatertKlageId.KlageUgyldigUUID,
        ).left()

        val klage = sak.klager.find {
            it.id == KlageId(klageId)
        } ?: return KunneIkkeOppdatereOmgjøringsbehandling.UgyldigKlagekobling(
            FantIkkeRelatertKlageId.KlageMåFinnesForKnytning,
        ).left()

        val tilknyttetBehandling = klage.tilknyttetBehandlingId()

        if (
            tilknyttetBehandling != null &&
            tilknyttetBehandling != behandlingId &&
            (
                !sak.harBehandling(tilknyttetBehandling) ||
                    sak.behandlingHolderPåKlagekobling(tilknyttetBehandling)
                )
        ) {
            return KunneIkkeOppdatereOmgjøringsbehandling.UgyldigKlagekobling(
                FantIkkeRelatertKlageId.KlageErAlleredeKnyttetTilBehandling,
            ).left()
        }

        return klage.finnRelatertIdForOmgjøring(
            revurderingsårsak = omgjøringsårsak,
            sakId = sakId,
            omgjøringsGrunn = cmd.omgjøringsgrunn,
            eksisterendeBehandlingId = behandlingId,
        ).mapLeft {
            KunneIkkeOppdatereOmgjøringsbehandling.UgyldigKlagekobling(it)
        }
    }
}
