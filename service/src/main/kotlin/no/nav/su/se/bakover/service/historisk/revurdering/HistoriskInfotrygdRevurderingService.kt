package no.nav.su.se.bakover.service.historisk.revurdering

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import dokument.domain.Dokument
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.brev.BrevService
import no.nav.su.se.bakover.common.Rekkefølge
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.regelspesifisering.Regelspesifisering
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.SakInfoNy
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.command.RevurderingForhåndsvarselBrevCommand
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskInfotrygdIngenYtelseÅrsak
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskInfotrygdTidslinjeRepo
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskInfotrygdYtelseForMåned
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskStønadId
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.OriginalHistoriskInfotrygdYtelsestidslinje
import no.nav.su.se.bakover.domain.historisk.revurdering.GjeldendeHistoriskInfotrygdMånedsdata
import no.nav.su.se.bakover.domain.historisk.revurdering.GjeldendeHistoriskInfotrygdVedtaksdata
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregning
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregningsgrunnlagForMåned
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdFradragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdManueltOpphør
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdMånedskilde
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingRepo
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtak
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksbrevvalg
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksoppsummering
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeBeregneHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeOppretteHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeSimulereHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.beregnRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.brev.KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando
import no.nav.su.se.bakover.domain.historisk.revurdering.brev.lagVedtaksbrevkommando
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdOppdragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdSimulering
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørKvittering
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørsforespørsel
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringClient
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringsforespørsel
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.KunneIkkeByggeHistoriskInfotrygdOppdragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.KunneIkkeSimulereHistoriskUtbetaling
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.harSammeVirkningSom
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.mottaker.ReferanseTypeMottaker
import no.nav.su.se.bakover.domain.sak.SakRepo
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtak
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtakMedUtbetaling
import no.nav.su.se.bakover.domain.vedtak.VedtakRepo
import no.nav.su.se.bakover.service.brev.lagreForhandsvarselMedKopi
import no.nav.su.se.bakover.service.brev.lagreVedtaksbrevMedKopi
import satser.domain.historisk.HistoriskInfotrygdSatskategori
import satser.domain.supplerendestønad.SatsFactoryForSupplerendeStønad
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import økonomi.domain.avstemming.Avstemmingsnøkkel
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.utbetaling.Utbetaling
import økonomi.domain.utbetaling.UtbetalingPublisher
import økonomi.domain.utbetaling.UtbetalingRepo
import økonomi.domain.utbetaling.Utbetalingslinje
import økonomi.domain.utbetaling.Utbetalingsrequest
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class HistoriskInfotrygdRevurderingService(
    private val sakRepo: SakRepo,
    private val tidslinjeRepo: HistoriskInfotrygdTidslinjeRepo,
    private val revurderingRepo: HistoriskInfotrygdRevurderingRepo,
    private val vedtakServiceForInfotrygd: VedtakServiceForInfotrygd,
    private val brevService: BrevService,
    private val mottakerService: MottakerService,
    private val sessionFactory: SessionFactory,
    private val clock: Clock,
    private val simuleringClient: HistoriskSimuleringClient,
    private val utbetalingRepo: UtbetalingRepo,
    private val utbetalingPublisher: UtbetalingPublisher,
) : HistoriskOpphørKvittering {
    fun opprett(
        command: OpprettHistoriskInfotrygdRevurderingCommand,
    ): Either<KunneIkkeOppretteHistoriskInfotrygdRevurderingService, HistoriskInfotrygdRevurdering> {
        // TODO: må sjekke her om det finnes vedtak senere i suapp
        if (command.periode.tilOgMed > sisteHistoriskeMåned.tilOgMed) {
            return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                .PeriodenGårForbiSisteHistoriskeMåned(sisteHistoriskeMåned)
                .left()
        }
        // TODO: må sjekek hele flyten her om det er opprett revurdering på revurdeirng av vedtak fra infotrygd
        val eksisterendeSak = sakRepo.hentSakInfoForIdent(command.fnr, Sakstype.ALDER)
        val førsteInnvilgedeMånedISUAPP = eksisterendeSak?.let {
            vedtakServiceForInfotrygd.hentFørsteInnvilgedeMånedFraSuAppVedtakForSak(it.sakId)
        }
        if (førsteInnvilgedeMånedISUAPP != null && command.periode.tilOgMed >= førsteInnvilgedeMånedISUAPP.fraOgMed) {
            return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                .OverlapperInnvilgetSuAppYtelse(førsteInnvilgedeMånedISUAPP)
                .left()
        }

        val projeksjonId = tidslinjeRepo
            .hentSisteFullførteProjeksjonIdForPerson(command.fnr.value)
            ?: return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                .FantIngenFullførtHistoriskProjeksjon
                .left()
        val grunnlag = tidslinjeRepo.hentOriginalTidslinjegrunnlag(
            projeksjonId = projeksjonId,
            personident = command.fnr.value,
            periode = command.periode,
        )
        val original = OriginalHistoriskInfotrygdYtelsestidslinje.bygg(
            projeksjonId = projeksjonId,
            periode = command.periode,
            grunnlag = grunnlag,
        )
        original.måneder.forEach { (måned, ytelse) ->
            when (ytelse) {
                is HistoriskInfotrygdYtelseForMåned.Ytelse -> Unit
                is HistoriskInfotrygdYtelseForMåned.IngenYtelse -> when (ytelse.årsak) {
                    HistoriskInfotrygdIngenYtelseÅrsak.INGEN_GJELDENDE_VEDTAK ->
                        return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                            .MånedManglerHistoriskVedtak(måned).left()
                    HistoriskInfotrygdIngenYtelseÅrsak.MANGLER_MÅNEDSBELØP ->
                        return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                            .MånedManglerHistoriskMånedsbeløp(måned).left()
                    HistoriskInfotrygdIngenYtelseÅrsak.FLERE_MÅNEDSBELØP ->
                        return KunneIkkeOppretteHistoriskInfotrygdRevurderingService
                            .MånedHarFlereHistoriskeMånedsbeløp(måned).left()
                    HistoriskInfotrygdIngenYtelseÅrsak.OPPHØRT -> Unit
                }
            }
        }
        val sak = eksisterendeSak ?: hentEllerOpprettAlderssak(command.fnr)
        val gjeldende = GjeldendeHistoriskInfotrygdVedtaksdata.bygg(
            original = original,
            iverksatteMånedsresultater = revurderingRepo.hentIverksatteMånedsresultater(sak.sakId, command.periode),
        )
        val revurdering = HistoriskInfotrygdRevurdering.opprett(
            sakId = sak.sakId,
            projeksjonId = projeksjonId,
            periode = command.periode,
            saksbehandler = command.saksbehandler,
            tidspunkt = Tidspunkt.now(clock),
            gjeldendeVedtaksdata = gjeldende,
        ).fold(
            ifLeft = {
                return when (it) {
                    KunneIkkeOppretteHistoriskInfotrygdRevurdering.BlandedeKildetyper ->
                        KunneIkkeOppretteHistoriskInfotrygdRevurderingService.BlandedeKildetyper
                    KunneIkkeOppretteHistoriskInfotrygdRevurdering.FeilProjeksjon,
                    is KunneIkkeOppretteHistoriskInfotrygdRevurdering.ManglerGjeldendeData,
                    is KunneIkkeOppretteHistoriskInfotrygdRevurdering.OverlapperÅpenBehandling,
                    -> KunneIkkeOppretteHistoriskInfotrygdRevurderingService.UgyldigHistoriskGrunnlag(it.toString())
                }.left()
            },
            ifRight = { it },
        )

        return revurderingRepo.opprett(revurdering).mapLeft {
            KunneIkkeOppretteHistoriskInfotrygdRevurderingService.LagringFeilet(it)
        }
    }

    fun hent(id: HistoriskInfotrygdRevurderingId) = revurderingRepo.hent(id)

    fun hentForPerson(fnr: Fnr): List<HistoriskInfotrygdRevurderingOversiktsrad> =
        sakRepo.hentSakInfoForIdent(fnr, Sakstype.ALDER)
            ?.let { revurderingRepo.hentForSak(it.sakId) }
            ?: emptyList()

    fun hentMedSakInfo(
        id: HistoriskInfotrygdRevurderingId,
    ): Pair<SakInfo, HistoriskInfotrygdRevurdering>? {
        val revurdering = revurderingRepo.hent(id) ?: return null
        val sakInfo = sakRepo.hentSakInfo(revurdering.sakId) ?: return null
        return sakInfo to revurdering
    }

    fun hentVedtaksoppsummeringMedSakInfo(
        id: HistoriskInfotrygdRevurderingsvedtakId,
    ): Pair<SakInfo, HistoriskInfotrygdVedtaksoppsummering>? {
        val vedtak = revurderingRepo.hentVedtaksoppsummering(id) ?: return null
        val sakInfo = sakRepo.hentSakInfo(vedtak.sakId) ?: return null
        return sakInfo to vedtak
    }

    fun hentMånedsgrunnlag(
        id: HistoriskInfotrygdRevurderingId,
    ): HistoriskInfotrygdMånedsgrunnlag? {
        val (sakInfo, revurdering) = hentMedSakInfo(id) ?: return null
        val grunnlag = tidslinjeRepo.hentOriginalTidslinjegrunnlag(
            projeksjonId = revurdering.projeksjonId,
            personident = sakInfo.fnr.value,
            periode = revurdering.periode,
        )
        val original = OriginalHistoriskInfotrygdYtelsestidslinje.bygg(
            projeksjonId = revurdering.projeksjonId,
            periode = revurdering.periode,
            grunnlag = grunnlag,
        )
        val gjeldende = GjeldendeHistoriskInfotrygdVedtaksdata.bygg(
            original = original,
            iverksatteMånedsresultater = revurderingRepo.hentIverksatteMånedsresultater(revurdering.sakId, revurdering.periode),
        )
        val stønadsstart = grunnlag.associate {
            it.stønadsavgrensning.stønadId to it.stønadsavgrensning.fraOgMed
        }
        return HistoriskInfotrygdMånedsgrunnlag(
            revurdering = revurdering,
            vedtaksgrunnlagSomRevurderes = gjeldende.tidslinje.values.map { måned ->
                måned.tilMånedsgrunnlag(stønadsstart)
            },
        )
    }

    fun beregn(
        id: HistoriskInfotrygdRevurderingId,
        command: BeregnHistoriskInfotrygdRevurderingCommand,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeBeregneHistoriskInfotrygdRevurderingService, HistoriskInfotrygdBeregningResultat> {
        val sakInfo = hentMedSakInfo(id)?.first
            ?: return KunneIkkeBeregneHistoriskInfotrygdRevurderingService.FantIkkeBehandling.left()
        var resultat: HistoriskInfotrygdBeregningResultat? = null
        return sjekkSåOppdaterRevurdering(id) { eksisterende ->
            val gjeldende = byggGjeldendeVedtaksdata(eksisterende, sakInfo.fnr)
            eksisterende.verifiserAtVedtakeneSomRevurderesIkkeHarForandretSeg(gjeldende).mapLeft {
                KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString())
            }.flatMap {
                val harEpsUførFlyktning = command.månedsgrunnlag.any {
                    it.bosituasjon ==
                        HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING
                }
                val satsFactory = if (harEpsUførFlyktning) {
                    SatsFactoryForSupplerendeStønad().gjeldende(clock)
                } else {
                    null
                }
                gjeldende.beregnRevurdering(
                    grunnlag = command.månedsgrunnlag,
                    satsFactory = satsFactory,
                ).mapLeft { feil ->
                    val begrunnelse = when (feil) {
                        is KunneIkkeBeregneHistoriskInfotrygdRevurdering.UgyldigValutakurs ->
                            "Ugyldig valutakurs for ${feil.måned}. Kontroller at kursen er et tall større enn null."
                        KunneIkkeBeregneHistoriskInfotrygdRevurdering.BlandetYtelseOgOpphør ->
                            "Beregningen gir ytelse i noen måneder og opphør i andre. " +
                                "Fradrag kan gi opphør selv om «Ytelse» er valgt, " +
                                "når beløpet etter fradrag er 0 kroner eller under minstegrensen. " +
                                "Kontroller fradragene. Perioder med ulikt utfall må revurderes hver for seg."
                        KunneIkkeBeregneHistoriskInfotrygdRevurdering.GrunnlagDekkerIkkeHelePerioden,
                        KunneIkkeBeregneHistoriskInfotrygdRevurdering.ManglerSatsFactory,
                        is KunneIkkeBeregneHistoriskInfotrygdRevurdering.ManglerGjeldendeData,
                        is KunneIkkeBeregneHistoriskInfotrygdRevurdering.ManglerVedtak,
                        is KunneIkkeBeregneHistoriskInfotrygdRevurdering.ManglerSats,
                        is KunneIkkeBeregneHistoriskInfotrygdRevurdering.EpsUførFlyktningFørJanuar2021,
                        -> feil.toString()
                    }
                    KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(begrunnelse)
                }
            }.flatMap { beregning ->
                beregning.lagResultat(gjeldende).mapLeft {
                    KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it)
                }.flatMap { beregningsresultat ->
                    eksisterende.oppdaterGrunnlag(
                        beregning = beregning,
                        saksbehandler = saksbehandler,
                        tidspunkt = Tidspunkt.now(clock),
                    ).mapLeft {
                        KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString())
                    }.map { oppdatert ->
                        resultat = beregningsresultat.copy(revurdering = oppdatert)
                        oppdatert
                    }
                }
            }
        }.mapLeft {
            when (it) {
                KunneIkkeEndreHistoriskInfotrygdRevurdering.FantIkkeBehandling ->
                    KunneIkkeBeregneHistoriskInfotrygdRevurderingService.FantIkkeBehandling
                is KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand ->
                    KunneIkkeBeregneHistoriskInfotrygdRevurderingService.UgyldigGrunnlag(it.begrunnelse)
            }
        }.map {
            requireNotNull(resultat)
        }
    }

    fun sendTilAttestering(
        id: HistoriskInfotrygdRevurderingId,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        sjekkSåOppdaterRevurdering(id) { eksisterende ->
            val sakInfo = sakRepo.hentSakInfo(eksisterende.sakId)
                ?: return@sjekkSåOppdaterRevurdering KunneIkkeEndreHistoriskInfotrygdRevurdering.FantIkkeBehandling.left()
            eksisterende.verifiserAtVedtakeneSomRevurderesIkkeHarForandretSeg(
                byggGjeldendeVedtaksdata(eksisterende, sakInfo.fnr),
            ).getOrElse {
                return@sjekkSåOppdaterRevurdering KunneIkkeEndreHistoriskInfotrygdRevurdering
                    .UgyldigTilstand(it.toString()).left()
            }
            eksisterende.sendTilAttestering(
                saksbehandler = saksbehandler,
                tidspunkt = Tidspunkt.now(clock),
            ).mapLeft { KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString()) }
        }

    fun simuler(
        id: HistoriskInfotrygdRevurderingId,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeSimulereHistoriskRevurderingService, HistoriskInfotrygdRevurdering> {
        val (sakInfo, eksisterende) = hentMedSakInfo(id)
            ?: return KunneIkkeSimulereHistoriskRevurderingService.FantIkkeBehandling.left()
        if (eksisterende.periode.fraOgMed.kreverKontrollAvHistoriskForsørgingstillegg()) {
            return KunneIkkeSimulereHistoriskRevurderingService
                .UgyldigGrunnlag(FORSØRGINGSTILLEGG_KREVER_KONTROLL).left()
        }
        eksisterende.validerForSimulering().getOrElse {
            return KunneIkkeSimulereHistoriskRevurderingService.UgyldigTilstand(it).left()
        }
        val grunnlag = HistoriskInfotrygdOppdragsgrunnlag.bygg(
            eksisterende,
            byggGjeldendeVedtaksdata(eksisterende, sakInfo.fnr),
        ).getOrElse {
            return KunneIkkeSimulereHistoriskRevurderingService.UgyldigOppdragsgrunnlag(it).left()
        }
        val utbetalinger = utbetalingRepo.hentOversendteUtbetalinger(sakInfo.sakId)
        // TODO:SOS vedta rev rev: Ved senere revurdering av vårt vedtak må historikken brukes til å korrigere SU-linjer
        // og videreføre eventuelle senere SU-utbetalinger uendret. En boolsk verdi om eksisterende oppdrag er ikke nok.
        val harEksisterendeSuOppdrag = utbetalinger.isNotEmpty() || revurderingRepo.finnesOpphørsmeldingForSak(sakInfo.sakId)
        val respons = simuleringClient.simulerHistorisk(
            HistoriskSimuleringsforespørsel(
                grunnlag = grunnlag,
                saksnummer = sakInfo.saksnummer,
                fnr = sakInfo.fnr,
                saksbehandler = saksbehandler,
                harEksisterendeSuOppdrag = harEksisterendeSuOppdrag,
            ),
        ).getOrElse {
            return KunneIkkeSimulereHistoriskRevurderingService.SimuleringFeilet(it).left()
        }
        if (!respons.erGyldigFor(sakInfo.fnr)) {
            return KunneIkkeSimulereHistoriskRevurderingService.UgyldigResultat.left()
        }

        val tidspunkt = Tidspunkt.now(clock)
        val oppdatert = eksisterende.simuler(
            resultat = HistoriskInfotrygdSimulering(
                grunnlag = requireNotNull(eksisterende.beregning),
                // TODO:SOS vedta rev rev: Når senere SU-linjer videreføres, lagre samme periode som faktisk ble simulert.
                // Den må følge de genererte utbetalingslinjene og kan da gå utover revurderingsperioden.
                simuleringsperiode = eksisterende.periode,
                simulert = tidspunkt,
                harEksisterendeSuOppdrag = harEksisterendeSuOppdrag,
                respons = respons,
                tidligereVedtaksbeløp = grunnlag.tidligereVedtaksbeløp,
            ),
            saksbehandler = saksbehandler,
            tidspunkt = tidspunkt,
        ).getOrElse { return KunneIkkeSimulereHistoriskRevurderingService.UgyldigTilstand(it).left() }
        revurderingRepo.lagre(oppdatert)
        return oppdatert.right()
    }

    fun underkjenn(
        id: HistoriskInfotrygdRevurderingId,
        attestant: NavIdentBruker.Attestant,
        begrunnelse: String,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        sjekkSåOppdaterRevurdering(id) { eksisterende ->
            eksisterende.underkjenn(
                attestant = attestant,
                begrunnelse = begrunnelse,
                tidspunkt = Tidspunkt.now(clock),
            ).mapLeft { KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString()) }
        }

    fun iverksett(
        id: HistoriskInfotrygdRevurderingId,
        attestant: NavIdentBruker.Attestant,
    ): Either<KunneIkkeIverksetteHistoriskRevurdering, HistoriskInfotrygdRevurdering> {
        val (sakInfo, behandling) = hentMedSakInfo(id)
            ?: return KunneIkkeIverksetteHistoriskRevurdering.FantIkkeBehandling.left()
        if (!behandling.erKlarForIverksettelse(attestant) || behandling.periode.fraOgMed.kreverKontrollAvHistoriskForsørgingstillegg()) {
            return KunneIkkeIverksetteHistoriskRevurdering.UgyldigTilstand.left()
        }
        val simulering = requireNotNull(behandling.simulering)
        if (
            utbetalingRepo.hentOversendteUtbetalinger(sakInfo.sakId).isNotEmpty() ||
            revurderingRepo.finnesOpphørsmeldingForSak(sakInfo.sakId)
        ) {
            return KunneIkkeIverksetteHistoriskRevurdering.IkkeStøttet.left()
        }
        val original = byggOriginalVedtaksdata(behandling, sakInfo.fnr)
        val gjeldende = byggGjeldendeVedtaksdata(behandling, original)
        val grunnlag = HistoriskInfotrygdOppdragsgrunnlag.bygg(behandling, gjeldende)
            .getOrElse {
                return if (it is KunneIkkeByggeHistoriskInfotrygdOppdragsgrunnlag.EndretVedtaksgrunnlag) {
                    KunneIkkeIverksetteHistoriskRevurdering.EndretGrunnlag.left()
                } else {
                    KunneIkkeIverksetteHistoriskRevurdering.IkkeStøttet.left()
                }
            }
        val tidspunkt = Tidspunkt.now(clock)
        val sending = kontrollsimulerForIverksettelse(sakInfo, attestant, grunnlag, tidspunkt, simulering)
            .getOrElse { return it.left() }
        val iverksatt = behandling.markerIverksatt(attestant, tidspunkt)
        val vedtak = HistoriskInfotrygdRevurderingsvedtak(
            id = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            revurderingId = id,
            sakId = sakInfo.sakId,
            utbetalingId = sending.utbetalingId,
            iverksatt = tidspunkt,
            attestant = attestant,
            beregning = simulering.grunnlag,
            opphørsmelding = (sending as? HistoriskSending.RentOpphør)?.melding,
        )
        return try {
            sessionFactory.withTransactionContext { tx ->
                revurderingRepo.låsSakForIverksettelse(sakInfo.sakId, tx)
                if (revurderingRepo.finnesVedtakForRevurdering(id, tx)) {
                    return@withTransactionContext KunneIkkeIverksetteHistoriskRevurdering.UgyldigTilstand.left()
                }
                if (
                    revurderingRepo.finnesUtbetalingForSak(sakInfo.sakId, tx) ||
                    revurderingRepo.finnesOpphørsmeldingForSak(sakInfo.sakId, tx)
                ) {
                    return@withTransactionContext KunneIkkeIverksetteHistoriskRevurdering.IkkeStøttet.left()
                }
                if (
                    behandling.verifiserAtVedtakeneSomRevurderesIkkeHarForandretSeg(
                        byggGjeldendeVedtaksdata(behandling, original, tx),
                    ).isLeft()
                ) {
                    return@withTransactionContext KunneIkkeIverksetteHistoriskRevurdering.EndretGrunnlag.left()
                }
                if (!revurderingRepo.lagreIverksettelse(iverksatt, behandling.status, behandling.oppdatert, tx)) {
                    return@withTransactionContext KunneIkkeIverksetteHistoriskRevurdering.EndretGrunnlag.left()
                }
                revurderingRepo.lagreVedtak(vedtak, tx)
                if (sending is HistoriskSending.FortsattYtelse) {
                    utbetalingRepo.opprettUtbetaling(sending.utbetaling, tx)
                }
                utbetalingPublisher.publishRequest(sending.melding).getOrElse {
                    throw HistoriskOversendingFeilet()
                }
                iverksatt.right()
            }
        } catch (_: HistoriskOversendingFeilet) {
            KunneIkkeIverksetteHistoriskRevurdering.SendingFeilet.left()
        }
    }

    private fun kontrollsimulerForIverksettelse(
        sakInfo: SakInfo,
        attestant: NavIdentBruker.Attestant,
        grunnlag: HistoriskInfotrygdOppdragsgrunnlag,
        tidspunkt: Tidspunkt,
        simulering: HistoriskInfotrygdSimulering,
    ): Either<KunneIkkeIverksetteHistoriskRevurdering, HistoriskSending> {
        if (grunnlag.månedsresultater.values.all { it is HistoriskInfotrygdRevurdertMånedsresultat.Opphør }) {
            val forespørsel = HistoriskOpphørsforespørsel(
                grunnlag = grunnlag,
                saksnummer = sakInfo.saksnummer,
                fnr = sakInfo.fnr,
                attestant = attestant,
                utbetalingId = UUID30.randomUUID(),
                avstemmingsnøkkel = Avstemmingsnøkkel(tidspunkt),
            )
            val kontroll = simuleringClient.kontrollsimulerRentOpphør(forespørsel)
                .getOrElse { return KunneIkkeIverksetteHistoriskRevurdering.SimuleringFeilet(it).left() }
            if (
                !simulering.respons.harSammeVirkningSom(kontroll.respons, grunnlag.periode, sakInfo.fnr) ||
                kontroll.simulering.hentTilUtbetaling().any { it.sum() > 0 } ||
                kontroll.simulering.oppsummering().periodeOppsummering.any { it.sumTotalUtbetaling != 0 }
            ) {
                return KunneIkkeIverksetteHistoriskRevurdering.KontrollsimuleringAvviker.left()
            }
            return HistoriskSending.RentOpphør(forespørsel.utbetalingId, kontroll.melding).right()
        }
        val utbetaling = byggUtbetalingMedFortsattYtelse(sakInfo, attestant, grunnlag, tidspunkt)
            ?: return KunneIkkeIverksetteHistoriskRevurdering.IkkeStøttet.left()
        val kontroll = simuleringClient.kontrollsimulerHistorisk(grunnlag, utbetaling)
            .getOrElse { return KunneIkkeIverksetteHistoriskRevurdering.SimuleringFeilet(it).left() }
        if (
            !simulering.respons.harSammeVirkningSom(kontroll.respons, grunnlag.periode, sakInfo.fnr) ||
            grunnlag.periode.måneder().zip(utbetaling.utbetalingslinjer).any { (måned, linje) ->
                kontroll.utbetaling.simulering.hentTotalUtbetaling(måned)?.sum() != linje.beløp
            }
        ) {
            return KunneIkkeIverksetteHistoriskRevurdering.KontrollsimuleringAvviker.left()
        }
        return HistoriskSending.FortsattYtelse(kontroll.utbetaling).right()
    }

    private sealed interface HistoriskSending {
        val utbetalingId: UUID30
        val melding: Utbetalingsrequest

        data class RentOpphør(override val utbetalingId: UUID30, override val melding: Utbetalingsrequest) : HistoriskSending

        data class FortsattYtelse(val utbetaling: Utbetaling.OversendtUtbetaling.UtenKvittering) : HistoriskSending {
            override val utbetalingId get() = utbetaling.id
            override val melding get() = utbetaling.utbetalingsrequest
        }
    }

    override fun finnesOpphørsmelding(sakId: UUID, utbetalingId: UUID30): Boolean =
        revurderingRepo.finnesOpphørsmelding(sakId, utbetalingId)

    override fun ferdigstillOpphør(
        sakInfo: SakInfo,
        utbetalingId: UUID30,
        kvittering: Kvittering,
        transaksjon: TransactionContext,
    ): Either<KunneIkkeFerdigstilleVedtakMedUtbetaling, Unit> =
        ferdigstillEtterKvittering(sakInfo, utbetalingId, kvittering, transaksjon)
            ?: KunneIkkeFerdigstilleVedtakMedUtbetaling.FantIkkeVedtakForUtbetalingId(utbetalingId).left()

    fun ferdigstillEtterKvittering(
        utbetaling: Utbetaling.OversendtUtbetaling.MedKvittering,
        transaksjon: TransactionContext?,
    ): Either<KunneIkkeFerdigstilleVedtakMedUtbetaling, Unit>? = ferdigstillEtterKvittering(
        SakInfo(utbetaling.sakId, utbetaling.saksnummer, utbetaling.fnr, utbetaling.sakstype),
        utbetaling.id,
        utbetaling.kvittering,
        transaksjon,
    )

    private fun ferdigstillEtterKvittering(
        sakInfo: SakInfo,
        utbetalingId: UUID30,
        kvittering: Kvittering,
        transaksjon: TransactionContext?,
    ): Either<KunneIkkeFerdigstilleVedtakMedUtbetaling, Unit>? = sessionFactory.withTransactionContext(transaksjon) { tx ->
        val behandling = revurderingRepo.hentLåstForUtbetaling(utbetalingId, tx)
            ?: return@withTransactionContext null
        if (
            !kvittering.erKvittertOk() ||
            behandling.vedtaksbrevvalg == HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND ||
            revurderingRepo.finnesVedtaksbrev(behandling.id, tx)
        ) {
            return@withTransactionContext Unit.right()
        }
        val brevgrunnlag = behandling.lagVedtaksbrevkommando(sakInfo).getOrElse {
            return@withTransactionContext KunneIkkeFerdigstilleVedtakMedUtbetaling.UgyldigHistoriskVedtaksbrev(utbetalingId).left()
        }
        val pdf = brevService.lagDokumentPdf(brevgrunnlag).getOrElse {
            return@withTransactionContext KunneIkkeFerdigstilleVedtak.KunneIkkeGenerereBrev(it).left()
        }
        if (pdf !is Dokument.UtenMetadata.Vedtak) {
            return@withTransactionContext KunneIkkeFerdigstilleVedtakMedUtbetaling.UgyldigHistoriskVedtaksbrev(utbetalingId).left()
        }
        val dokument = pdf.leggTilMetadata(
            Dokument.Metadata(sakId = behandling.sakId, historiskRevurderingId = behandling.id.value),
        )
        lagreVedtaksbrevMedKopi(
            brevService = brevService,
            mottakerService = mottakerService,
            referanseType = ReferanseTypeMottaker.HISTORISK_INFOTRYGD_REVURDERING,
            referanseId = behandling.id.value,
            sakId = behandling.sakId,
        )(dokument, tx, null)
        Unit.right()
    }

    private fun byggUtbetalingMedFortsattYtelse(
        sakInfo: SakInfo,
        attestant: NavIdentBruker.Attestant,
        grunnlag: HistoriskInfotrygdOppdragsgrunnlag,
        tidspunkt: Tidspunkt,
    ): Utbetaling.UtbetalingForSimulering? {
        var forrigeLinje: Utbetalingslinje.Ny? = null
        val rekkefølge = Rekkefølge.generator()
        val linjer = grunnlag.månedsresultater.map { (måned, resultat) ->
            val ytelse = resultat as? HistoriskInfotrygdRevurdertMånedsresultat.Ytelse ?: return null
            val beløp = try {
                ytelse.beløp.intValueExact()
            } catch (_: ArithmeticException) {
                return null
            }
            Utbetalingslinje.Ny(
                opprettet = tidspunkt,
                rekkefølge = rekkefølge.neste(),
                fraOgMed = måned.fraOgMed,
                tilOgMed = måned.tilOgMed,
                forrigeUtbetalingslinjeId = forrigeLinje?.id,
                beløp = beløp,
                uføregrad = null,
            ).also { forrigeLinje = it }
        }.toNonEmptyListOrNull() ?: return null
        return Utbetaling.UtbetalingForSimulering(
            opprettet = tidspunkt,
            sakId = sakInfo.sakId,
            saksnummer = sakInfo.saksnummer,
            fnr = sakInfo.fnr,
            utbetalingslinjer = linjer,
            behandler = attestant,
            avstemmingsnøkkel = Avstemmingsnøkkel(tidspunkt),
            sakstype = sakInfo.type,
        )
    }

    data class HistoriskInfotrygdMånedsgrunnlag(
        val revurdering: HistoriskInfotrygdRevurdering,
        val vedtaksgrunnlagSomRevurderes: List<HistoriskInfotrygdMånedsgrunnlagForMåned>,
    )

    sealed interface HistoriskInfotrygdMånedsgrunnlagForMåned {
        val måned: Måned

        data class Ytelse(
            override val måned: Måned,
            val stønadsstart: LocalDate?,
            val opprinneligStønadId: Long,
            val opprinneligVedtakId: Long,
            val oppdragId: String?,
            val kilde: HistoriskInfotrygdMånedskilde,
            val sats: BigDecimal,
            val samletFradrag: BigDecimal,
            val fradragsgrunnlag: HistoriskInfotrygdFradragsgrunnlag,
            val ytelsesbeløp: BigDecimal,
            val foreslåttBosituasjon: HistoriskInfotrygdRevurderingsbosituasjon?,
            val foreslåttSatskategori: String?,
            val kreverKontrollAvHistoriskForsørgingstillegg: Boolean,
        ) : HistoriskInfotrygdMånedsgrunnlagForMåned

        data class IngenYtelse(
            override val måned: Måned,
            val opprinneligStønadId: Long?,
            val opprinneligVedtakId: Long?,
            val oppdragId: String?,
            val kilde: HistoriskInfotrygdMånedskilde,
        ) : HistoriskInfotrygdMånedsgrunnlagForMåned
    }

    private class HistoriskOversendingFeilet : RuntimeException()

    private fun GjeldendeHistoriskInfotrygdMånedsdata.tilMånedsgrunnlag(
        stønadsstart: Map<HistoriskStønadId, LocalDate?>,
    ): HistoriskInfotrygdMånedsgrunnlagForMåned = when (this) {
        is GjeldendeHistoriskInfotrygdMånedsdata.Ytelse -> {
            val startdato = stønadsstart[opprinneligStønadId]
            HistoriskInfotrygdMånedsgrunnlagForMåned.Ytelse(
                måned = måned,
                stønadsstart = startdato,
                opprinneligStønadId = opprinneligStønadId.value,
                opprinneligVedtakId = opprinneligVedtakId.value,
                oppdragId = oppdragId,
                kilde = kilde,
                sats = sats,
                samletFradrag = fradrag,
                fradragsgrunnlag = fradragsgrunnlag,
                ytelsesbeløp = beløp,
                foreslåttBosituasjon = bosituasjon,
                foreslåttSatskategori = bosituasjon?.historiskSatskategori()?.name,
                kreverKontrollAvHistoriskForsørgingstillegg =
                startdato.kreverKontrollAvHistoriskForsørgingstillegg(),
            )
        }
        is GjeldendeHistoriskInfotrygdMånedsdata.IngenYtelse ->
            HistoriskInfotrygdMånedsgrunnlagForMåned.IngenYtelse(
                måned = måned,
                opprinneligStønadId = opprinneligStønadId?.value,
                opprinneligVedtakId = opprinneligVedtakId?.value,
                oppdragId = oppdragId,
                kilde = kilde,
            )
    }

    private fun LocalDate?.kreverKontrollAvHistoriskForsørgingstillegg(): Boolean =
        this?.isBefore(LocalDate.of(2015, 1, 1)) == true

    fun avslutt(
        id: HistoriskInfotrygdRevurderingId,
        saksbehandler: NavIdentBruker.Saksbehandler,
        begrunnelse: String,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        sjekkSåOppdaterRevurdering(id, kontrollerHistoriskForsørgingstillegg = false) { eksisterende ->
            eksisterende.avslutt(
                saksbehandler = saksbehandler,
                begrunnelse = begrunnelse,
                tidspunkt = Tidspunkt.now(clock),
            ).mapLeft { KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString()) }
        }

    fun oppdaterVedtaksbrev(
        id: HistoriskInfotrygdRevurderingId,
        valg: HistoriskInfotrygdVedtaksbrevvalg.Valgt,
        fritekst: String?,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        sjekkSåOppdaterRevurdering(id) { eksisterende ->
            eksisterende.oppdaterVedtaksbrev(
                valg = valg,
                fritekst = fritekst,
                saksbehandler = saksbehandler,
                tidspunkt = Tidspunkt.now(clock),
            ).mapLeft { KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString()) }
        }

    fun lagVedtaksbrevutkast(
        id: HistoriskInfotrygdRevurderingId,
    ): Either<KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast, PdfA> {
        val (sakInfo, revurdering) = hentMedSakInfo(id)
            ?: return KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.FantIkkeBehandling.left()
        if (revurdering.vedtaksbrevvalg != HistoriskInfotrygdVedtaksbrevvalg.SEND) {
            return KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.SkalIkkeSendeBrev.left()
        }
        return revurdering.lagVedtaksbrevkommando(sakInfo).mapLeft {
            KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.KunneIkkeLageBrevgrunnlag(it)
        }.flatMap { command ->
            brevService.lagDokumentPdf(command).mapLeft {
                KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast.KunneIkkeGenererePdf(it)
            }.map { it.generertDokument }
        }
    }

    fun lagForhåndsvarselutkast(
        id: HistoriskInfotrygdRevurderingId,
        fritekst: String,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeLageHistoriskInfotrygdForhåndsvarsel, PdfA> {
        val (sakInfo, revurdering) = hentMedSakInfo(id)
            ?: return KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.FantIkkeBehandling.left()
        if (revurdering.beregning == null) {
            return KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.ManglerBeregning.left()
        }
        if (fritekst.isBlank()) {
            return KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.ManglerFritekst.left()
        }
        return brevService.lagDokumentPdf(
            RevurderingForhåndsvarselBrevCommand(
                fødselsnummer = sakInfo.fnr,
                saksnummer = sakInfo.saksnummer,
                sakstype = sakInfo.type,
                saksbehandler = saksbehandler,
                fritekst = fritekst,
            ),
        ).mapLeft {
            KunneIkkeLageHistoriskInfotrygdForhåndsvarsel.KunneIkkeGenererePdf(it)
        }.map { it.generertDokument }
    }

    fun velgÅIkkeSendeForhåndsvarsel(
        id: HistoriskInfotrygdRevurderingId,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        sjekkSåOppdaterRevurdering(id) { eksisterende ->
            eksisterende.velgÅIkkeSendeForhåndsvarsel(
                saksbehandler = saksbehandler,
                tidspunkt = Tidspunkt.now(clock),
            ).mapLeft { KunneIkkeEndreHistoriskInfotrygdRevurdering.UgyldigTilstand(it.toString()) }
        }

    fun sendForhåndsvarsel(
        id: HistoriskInfotrygdRevurderingId,
        fritekst: String,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel, HistoriskInfotrygdRevurdering> {
        val (sakInfo, eksisterende) = hentMedSakInfo(id)
            ?: return KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.FantIkkeBehandling.left()
        if (eksisterende.periode.fraOgMed.kreverKontrollAvHistoriskForsørgingstillegg()) {
            return KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
                .UgyldigTilstand(FORSØRGINGSTILLEGG_KREVER_KONTROLL).left()
        }
        val oppdatert = eksisterende.markerForhåndsvarselSomSendt(
            fritekst = fritekst,
            saksbehandler = saksbehandler,
            tidspunkt = Tidspunkt.now(clock),
        ).mapLeft {
            KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.UgyldigTilstand(it.toString())
        }.fold(ifLeft = { return it.left() }, ifRight = { it })
        val dokumentUtenMetadata = brevService.lagDokumentPdf(
            RevurderingForhåndsvarselBrevCommand(
                fødselsnummer = sakInfo.fnr,
                saksnummer = sakInfo.saksnummer,
                sakstype = sakInfo.type,
                saksbehandler = saksbehandler,
                fritekst = fritekst,
            ),
        ).mapLeft {
            KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.KunneIkkeGenererePdf(it)
        }.fold(ifLeft = { return it.left() }, ifRight = { it })
        val dokument = when (dokumentUtenMetadata) {
            is Dokument.UtenMetadata.Informasjon.Viktig ->
                dokumentUtenMetadata.leggTilMetadata(
                    Dokument.Metadata(
                        sakId = eksisterende.sakId,
                        historiskRevurderingId = eksisterende.id.value,
                    ),
                )
            else -> return KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel.UventetDokumenttype.left()
        }
        val lagreDokument = lagreForhandsvarselMedKopi(
            brevService = brevService,
            mottakerService = mottakerService,
            referanseType = ReferanseTypeMottaker.HISTORISK_INFOTRYGD_REVURDERING,
            referanseId = eksisterende.id.value,
            sakId = eksisterende.sakId,
        )
        sessionFactory.withTransactionContext { tx ->
            lagreDokument(dokument, tx)
            revurderingRepo.lagre(oppdatert, tx)
        }
        return oppdatert.right()
    }

    private fun sjekkSåOppdaterRevurdering(
        id: HistoriskInfotrygdRevurderingId,
        kontrollerHistoriskForsørgingstillegg: Boolean = true,
        endring: (
            HistoriskInfotrygdRevurdering,
        ) -> Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering>,
    ): Either<KunneIkkeEndreHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> {
        val eksisterende = revurderingRepo.hent(id)
            ?: return KunneIkkeEndreHistoriskInfotrygdRevurdering.FantIkkeBehandling.left()
        if (
            kontrollerHistoriskForsørgingstillegg &&
            eksisterende.periode.fraOgMed.kreverKontrollAvHistoriskForsørgingstillegg()
        ) {
            return KunneIkkeEndreHistoriskInfotrygdRevurdering
                .UgyldigTilstand(FORSØRGINGSTILLEGG_KREVER_KONTROLL).left()
        }
        return endring(eksisterende).map { oppdatert ->
            revurderingRepo.lagre(oppdatert)
            oppdatert
        }
    }

    private fun hentEllerOpprettAlderssak(fnr: Fnr): SakInfo {
        sakRepo.hentSakInfoForIdent(fnr, Sakstype.ALDER)?.let { return it }
        val nySak = SakInfoNy(
            sakId = UUID.randomUUID(),
            fnr = fnr,
            type = Sakstype.ALDER,
        )
        sakRepo.opprettSak(nySak)
        return requireNotNull(sakRepo.hentSakInfoForIdent(fnr, Sakstype.ALDER)) {
            "Fant ikke alderssak etter opprettelse"
        }
    }

    private fun byggGjeldendeVedtaksdata(
        revurdering: HistoriskInfotrygdRevurdering,
        fnr: Fnr,
    ): GjeldendeHistoriskInfotrygdVedtaksdata =
        byggGjeldendeVedtaksdata(revurdering, byggOriginalVedtaksdata(revurdering, fnr))

    private fun byggOriginalVedtaksdata(
        revurdering: HistoriskInfotrygdRevurdering,
        fnr: Fnr,
    ): OriginalHistoriskInfotrygdYtelsestidslinje {
        val grunnlag = tidslinjeRepo.hentOriginalTidslinjegrunnlag(
            projeksjonId = revurdering.projeksjonId,
            personident = fnr.value,
            periode = revurdering.periode,
        )
        return OriginalHistoriskInfotrygdYtelsestidslinje.bygg(
            projeksjonId = revurdering.projeksjonId,
            periode = revurdering.periode,
            grunnlag = grunnlag,
        )
    }

    private fun byggGjeldendeVedtaksdata(
        revurdering: HistoriskInfotrygdRevurdering,
        original: OriginalHistoriskInfotrygdYtelsestidslinje,
        transaksjon: TransactionContext? = null,
    ): GjeldendeHistoriskInfotrygdVedtaksdata = GjeldendeHistoriskInfotrygdVedtaksdata.bygg(
        original = original,
        iverksatteMånedsresultater = revurderingRepo.hentIverksatteMånedsresultater(revurdering.sakId, revurdering.periode, transaksjon),
    )
}

sealed interface KunneIkkeIverksetteHistoriskRevurdering {
    data object FantIkkeBehandling : KunneIkkeIverksetteHistoriskRevurdering
    data object UgyldigTilstand : KunneIkkeIverksetteHistoriskRevurdering
    data object IkkeStøttet : KunneIkkeIverksetteHistoriskRevurdering
    data object EndretGrunnlag : KunneIkkeIverksetteHistoriskRevurdering
    data object KontrollsimuleringAvviker : KunneIkkeIverksetteHistoriskRevurdering
    data object SendingFeilet : KunneIkkeIverksetteHistoriskRevurdering
    data class SimuleringFeilet(val feil: KunneIkkeSimulereHistoriskUtbetaling) : KunneIkkeIverksetteHistoriskRevurdering
}

data class BeregnHistoriskInfotrygdRevurderingCommand(
    val månedsgrunnlag: List<HistoriskInfotrygdBeregningsgrunnlagForMåned>,
)

data class HistoriskInfotrygdBeregningResultat(
    val revurdering: HistoriskInfotrygdRevurdering?,
    val økonomiskRetning: HistoriskInfotrygdØkonomiskRetning,
    val måneder: List<HistoriskInfotrygdBeregningResultatForMåned>,
)

data class HistoriskInfotrygdBeregningResultatForMåned(
    val måned: Måned,
    val satskategori: HistoriskInfotrygdSatskategori?,
    val bosituasjon: HistoriskInfotrygdRevurderingsbosituasjon,
    val sats: BigDecimal,
    val epsFribeløp: BigDecimal,
    val epsFradrag: BigDecimal,
    val sumFradrag: BigDecimal,
    val fradrag: List<FradragForMåned>,
    val benyttetRegel: Regelspesifisering,
    val manueltOpphør: HistoriskInfotrygdManueltOpphør?,
    val gammeltBeløp: BigDecimal,
    val nyttBeløp: BigDecimal,
    val differanse: BigDecimal,
    val nyttResultat: String,
    val opphørsgrunn: String?,
)

enum class HistoriskInfotrygdØkonomiskRetning {
    INGEN_ENDRING,
    ETTERBETALING,
    FEILUTBETALING,
}

sealed interface KunneIkkeBeregneHistoriskInfotrygdRevurderingService {
    data object FantIkkeBehandling : KunneIkkeBeregneHistoriskInfotrygdRevurderingService
    data class UgyldigGrunnlag(val begrunnelse: String) : KunneIkkeBeregneHistoriskInfotrygdRevurderingService
}

private fun HistoriskInfotrygdBeregning.lagResultat(
    gjeldende: GjeldendeHistoriskInfotrygdVedtaksdata,
): Either<String, HistoriskInfotrygdBeregningResultat> {
    val måneder = månedsresultater.map { (måned, resultat) ->
        val gammeltBeløp = when (val gammelt = gjeldende.forMåned(måned)) {
            is GjeldendeHistoriskInfotrygdMånedsdata.Ytelse -> gammelt.beløp
            is GjeldendeHistoriskInfotrygdMånedsdata.IngenYtelse -> BigDecimal.ZERO
            null -> return "Mangler gjeldende data for $måned".left()
        }
        val nyttBeløp = when (resultat) {
            is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> resultat.beløp
            is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> BigDecimal.ZERO
        }
        HistoriskInfotrygdBeregningResultatForMåned(
            måned = måned,
            satskategori = resultat.bosituasjon.historiskSatskategori(),
            bosituasjon = resultat.bosituasjon,
            sats = resultat.sats,
            epsFribeløp = resultat.epsFribeløp,
            epsFradrag = resultat.epsFradrag,
            sumFradrag = resultat.sumFradrag,
            fradrag = resultat.fradrag,
            benyttetRegel = resultat.benyttetRegel,
            manueltOpphør = (resultat as? HistoriskInfotrygdRevurdertMånedsresultat.Opphør)
                ?.takeIf { it.manueltOpphør }
                ?.let {
                    HistoriskInfotrygdManueltOpphør(
                        opphørsgrunn = it.opphørsgrunn,
                    )
                },
            gammeltBeløp = gammeltBeløp,
            nyttBeløp = nyttBeløp,
            differanse = nyttBeløp - gammeltBeløp,
            nyttResultat = when (resultat) {
                is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> "YTELSE"
                is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> "OPPHØR"
            },
            opphørsgrunn = (resultat as? HistoriskInfotrygdRevurdertMånedsresultat.Opphør)
                ?.opphørsgrunn
                ?.name,
        )
    }
    val harEtterbetaling = måneder.any { it.differanse.signum() > 0 }
    val harFeilutbetaling = måneder.any { it.differanse.signum() < 0 }
    if (harEtterbetaling && harFeilutbetaling) {
        return "Behandlingen har både etterbetaling og feilutbetaling og må deles".left()
    }
    return HistoriskInfotrygdBeregningResultat(
        revurdering = null,
        økonomiskRetning = when {
            harEtterbetaling -> HistoriskInfotrygdØkonomiskRetning.ETTERBETALING
            harFeilutbetaling -> HistoriskInfotrygdØkonomiskRetning.FEILUTBETALING
            else -> HistoriskInfotrygdØkonomiskRetning.INGEN_ENDRING
        },
        måneder = måneder,
    ).right()
}

data class OpprettHistoriskInfotrygdRevurderingCommand(
    val fnr: Fnr,
    val periode: Periode,
    val saksbehandler: NavIdentBruker.Saksbehandler,
)

sealed interface KunneIkkeOppretteHistoriskInfotrygdRevurderingService {
    data object BlandedeKildetyper : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
    data object FantIngenFullførtHistoriskProjeksjon : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
    data class PeriodenGårForbiSisteHistoriskeMåned(val sisteMåned: Måned) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
    data class MånedManglerHistoriskVedtak(val måned: Måned) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
    data class MånedManglerHistoriskMånedsbeløp(val måned: Måned) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
    data class MånedHarFlereHistoriskeMånedsbeløp(val måned: Måned) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService

    data class OverlapperInnvilgetSuAppYtelse(val førsteInnvilgedeMåned: Måned) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService

    data class UgyldigHistoriskGrunnlag(val begrunnelse: String) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService

    data class LagringFeilet(val feil: KunneIkkeOppretteHistoriskInfotrygdRevurdering) : KunneIkkeOppretteHistoriskInfotrygdRevurderingService
}

sealed interface KunneIkkeEndreHistoriskInfotrygdRevurdering {
    data object FantIkkeBehandling : KunneIkkeEndreHistoriskInfotrygdRevurdering
    data class UgyldigTilstand(val begrunnelse: String) : KunneIkkeEndreHistoriskInfotrygdRevurdering
}

sealed interface KunneIkkeSimulereHistoriskRevurderingService {
    data object FantIkkeBehandling : KunneIkkeSimulereHistoriskRevurderingService
    data object UgyldigResultat : KunneIkkeSimulereHistoriskRevurderingService
    data class UgyldigGrunnlag(val begrunnelse: String) : KunneIkkeSimulereHistoriskRevurderingService
    data class UgyldigTilstand(
        val feil: KunneIkkeSimulereHistoriskInfotrygdRevurdering,
    ) : KunneIkkeSimulereHistoriskRevurderingService
    data class UgyldigOppdragsgrunnlag(
        val feil: KunneIkkeByggeHistoriskInfotrygdOppdragsgrunnlag,
    ) : KunneIkkeSimulereHistoriskRevurderingService
    data class SimuleringFeilet(
        val feil: KunneIkkeSimulereHistoriskUtbetaling,
    ) : KunneIkkeSimulereHistoriskRevurderingService
}

sealed interface KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast {
    data object FantIkkeBehandling : KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast
    data object SkalIkkeSendeBrev : KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast
    data class KunneIkkeLageBrevgrunnlag(
        val feil: KunneIkkeLageHistoriskInfotrygdVedtaksbrevkommando,
    ) : KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast
    data class KunneIkkeGenererePdf(
        val feil: KunneIkkeLageDokument,
    ) : KunneIkkeLageHistoriskInfotrygdVedtaksbrevutkast
}

sealed interface KunneIkkeLageHistoriskInfotrygdForhåndsvarsel {
    data object FantIkkeBehandling : KunneIkkeLageHistoriskInfotrygdForhåndsvarsel
    data object ManglerBeregning : KunneIkkeLageHistoriskInfotrygdForhåndsvarsel
    data object ManglerFritekst : KunneIkkeLageHistoriskInfotrygdForhåndsvarsel
    data class KunneIkkeGenererePdf(val feil: KunneIkkeLageDokument) : KunneIkkeLageHistoriskInfotrygdForhåndsvarsel
}

sealed interface KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel {
    data object FantIkkeBehandling : KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
    data object UventetDokumenttype : KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
    data class UgyldigTilstand(val begrunnelse: String) : KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
    data class KunneIkkeGenererePdf(val feil: KunneIkkeLageDokument) : KunneIkkeSendeHistoriskInfotrygdForhåndsvarsel
}

fun interface VedtakServiceForInfotrygd {
    fun hentFørsteInnvilgedeMånedFraSuAppVedtakForSak(sakId: UUID): Måned?
}

/** Ordinære vedtak brukes bare til å avgrense perioden, ikke som historisk beregningsgrunnlag. */
class VedtakServiceForInfotrygdImpl(
    private val vedtakRepo: VedtakRepo,
) : VedtakServiceForInfotrygd {
    override fun hentFørsteInnvilgedeMånedFraSuAppVedtakForSak(sakId: UUID): Måned? =
        vedtakRepo.hentVedtakSomKanRevurderesForSak(sakId)
            .asSequence()
            .filter { it.erInnvilget() }
            .map { it.periode.fraOgMed }
            .minOrNull()
            ?.let { Måned.fra(YearMonth.from(it)) }
}

// TODO Avklar endelig skjæringsdato. Juni 2026 er foreløpig veiledende. -> mer nøyaktig blir denne grensa veilende deretter første vedtaksperiode OK i suapp.
private val sisteHistoriskeMåned = Måned.fra(YearMonth.of(2026, 6))

private const val FORSØRGINGSTILLEGG_KREVER_KONTROLL =
    "Revurderinger med startdato før 1. januar 2015 er sperret."
