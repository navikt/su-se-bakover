package no.nav.su.se.bakover.database.historisk

import arrow.core.left
import arrow.core.right
import dokument.domain.Brevtype
import dokument.domain.Dokument
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.regelspesifisering.Regelspesifiseringer
import no.nav.su.se.bakover.common.domain.sak.SakInfoNy
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.common.tid.periode.januar
import no.nav.su.se.bakover.common.tid.periode.mars
import no.nav.su.se.bakover.domain.historisk.InfotrygdTabeller
import no.nav.su.se.bakover.domain.historisk.NyHistoriskTabellimport
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskStønadId
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskVedtakId
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.SlettHistoriskAlderProjeksjonResultat
import no.nav.su.se.bakover.domain.historisk.revurdering.GjeldendeHistoriskInfotrygdMånedsdata
import no.nav.su.se.bakover.domain.historisk.revurdering.GjeldendeHistoriskInfotrygdVedtaksdata
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdAttestering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregning
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregningsgrunnlagForMåned
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdManueltOpphør
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdMånedskilde
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingStatus
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtak
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksbrevvalg
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeOppretteHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.beregnRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdSimulering
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.test.TikkendeKlokke
import no.nav.su.se.bakover.test.dokumentUtenMetadataInformasjonViktig
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.hendelse.defaultHendelseMetadata
import no.nav.su.se.bakover.test.hendelse.jmsHendelseMetadata
import no.nav.su.se.bakover.test.historisk.HistoriskInfotrygdOppdragTestdata
import no.nav.su.se.bakover.test.persistence.DbExtension
import no.nav.su.se.bakover.test.persistence.TestDataHelper
import no.nav.su.se.bakover.test.utbetaling.kvittering.råUtbetalingskvitteringhendelse
import no.nav.su.se.bakover.test.utbetaling.kvittering.utbetalingskvitteringPåSakHendelse
import no.nav.su.se.bakover.test.utbetaling.oversendtUtbetalingMedKvittering
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.postgresql.util.PSQLException
import satser.domain.supplerendestønad.SatsFactoryForSupplerendeStønad
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import vilkår.inntekt.domain.grunnlag.Fradragstype
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.utbetaling.Utbetalinger
import økonomi.domain.utbetaling.Utbetalingsrequest
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

@ExtendWith(DbExtension::class)
internal class HistoriskInfotrygdRevurderingPostgresRepoTest(
    private val dataSource: DataSource,
) {
    @Test
    fun `lagrer vedtaksreferanser og hindrer overlappende åpne behandlinger`() {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        val fnr = Fnr.generer()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = fnr, type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val gjeldendeVedtaksdata = gjeldendeVedtaksdata(importId)
        val første = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = periode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldendeVedtaksdata,
        ).shouldBeRight()

        val projeksjonRepo = HistoriskAlderProjeksjonPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        projeksjonRepo.slettProjeksjon(importId) shouldBe SlettHistoriskAlderProjeksjonResultat.SLETTET
        val nyKjøring = projeksjonRepo.startProjeksjon(importId)
        projeksjonRepo.fullførProjeksjon(importId, nyKjøring, antallStønader = 0)
        val nyFullført = requireNotNull(projeksjonRepo.hentProjeksjon(importId)?.fullført)

        repo.opprett(første, projeksjonFullført).shouldBeLeft() shouldBe
            KunneIkkeOppretteHistoriskInfotrygdRevurdering.ProjeksjonEndret
        repo.opprett(første, nyFullført).shouldBeRight()
        projeksjonRepo.slettProjeksjon(importId) shouldBe SlettHistoriskAlderProjeksjonResultat.I_BRUK
        repo.hent(første.id) shouldBe første

        val overlappende = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = januar,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldendeVedtaksdata,
        ).shouldBeRight()
        repo.opprett(overlappende, nyFullført).shouldBeLeft() shouldBe
            KunneIkkeOppretteHistoriskInfotrygdRevurdering.OverlapperÅpenBehandling(
                eksisterendeRevurderingId = første.id,
                sakId = første.sakId,
            )

        val avsluttet = første.avslutt(
            saksbehandler = saksbehandler,
            begrunnelse = "Behandlingen skal ikke gjennomføres.",
            tidspunkt = opprettet.plusUnits(1),
        ).shouldBeRight()
        repo.lagre(avsluttet)
        repo.hent(første.id) shouldBe avsluttet

        repo.opprett(overlappende, nyFullført).shouldBeRight()
        repo.hent(overlappende.id) shouldBe overlappende
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `lagrer beregnet historisk revurdering med regeltre per måned`(manueltOpphør: Boolean) {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = Fnr.generer(), type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val gjeldende = gjeldendeVedtaksdata(importId)
        val revurdering = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = periode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldende,
        ).shouldBeRight()
        repo.opprett(revurdering, projeksjonFullført).shouldBeRight()

        val beregning = gjeldende.beregnRevurdering(
            periode.måneder().map { måned ->
                HistoriskInfotrygdBeregningsgrunnlagForMåned(
                    måned = måned,
                    bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG,
                    fradrag = emptyList(),
                    manueltOpphør = if (manueltOpphør) HistoriskInfotrygdManueltOpphør(Opphørsgrunn.FORMUE) else null,
                )
            },
        ).shouldBeRight()
        val oppdatert = revurdering.oppdaterGrunnlag(
            beregning = beregning,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet.plusUnits(1),
        ).shouldBeRight()

        repo.lagre(oppdatert)
        repo.hent(revurdering.id) shouldBe oppdatert

        val utenForhåndsvarsel = oppdatert.velgÅIkkeSendeForhåndsvarsel(
            saksbehandler = saksbehandler,
            tidspunkt = opprettet.plusUnits(2),
        ).shouldBeRight()
        repo.lagre(utenForhåndsvarsel)
        repo.hent(revurdering.id) shouldBe utenForhåndsvarsel
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `lagrer og gjenleser simulering før attestering`(lagreVedOpprettelse: Boolean) {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        val fnr = Fnr.generer()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = fnr, type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val gjeldende = gjeldendeVedtaksdata(importId)
        val beregning = gjeldende.beregnRevurdering(
            periode.måneder().map { måned ->
                HistoriskInfotrygdBeregningsgrunnlagForMåned(
                    måned = måned,
                    bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG,
                    fradrag = emptyList(),
                )
            },
        ).shouldBeRight()
        val beregnet = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = periode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldende,
        ).shouldBeRight().oppdaterGrunnlag(
            beregning = beregning,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet.plusUnits(1),
        ).shouldBeRight()
        val simulert = opprettet.plusUnits(2)
        val medSimulering = beregnet.simuler(
            resultat = HistoriskInfotrygdSimulering(
                grunnlag = beregning,
                simuleringsperiode = periode,
                simulert = simulert,
                harEksisterendeSuOppdrag = false,
                respons = HistoriskInfotrygdOppdragTestdata.simuleringsrespons(fnr, periode),
                tidligereVedtaksbeløp = mapOf(januar to BigDecimal(3423), februar to BigDecimal(5600)),
            ),
            saksbehandler = saksbehandler,
            tidspunkt = simulert,
        ).shouldBeRight()

        if (lagreVedOpprettelse) {
            repo.opprett(medSimulering, projeksjonFullført).shouldBeRight()
        } else {
            repo.opprett(beregnet, projeksjonFullført).shouldBeRight()
            repo.hent(beregnet.id) shouldBe beregnet
            repo.lagre(medSimulering)
        }

        val hentet = requireNotNull(repo.hent(medSimulering.id))
        hentet shouldBe medSimulering
        repo.hentForSak(sakId).single().also {
            it.id shouldBe medSimulering.id
            it.status shouldBe medSimulering.status
            it.vedtak shouldBe null
        }

        val klarTilAttestering = hentet.oppdaterVedtaksbrev(
            HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND,
            null,
            saksbehandler,
            simulert.plusUnits(1),
        ).shouldBeRight().velgÅIkkeSendeForhåndsvarsel(
            saksbehandler,
            simulert.plusUnits(2),
        ).shouldBeRight()
        repo.lagre(klarTilAttestering)
        val gjenlest = requireNotNull(repo.hent(hentet.id))
        val tilAttestering = gjenlest.sendTilAttestering(
            saksbehandler,
            simulert.plusUnits(3),
        ).shouldBeRight()
        repo.lagre(tilAttestering)
        repo.hent(hentet.id)?.status shouldBe HistoriskInfotrygdRevurderingStatus.TIL_ATTESTERING

        repo.hent(hentet.id) shouldBe tilAttestering
    }

    @Test
    fun `ny beregning fjerner persistert simulering`() {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        val fnr = Fnr.generer()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = fnr, type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val gjeldende = gjeldendeVedtaksdata(importId)
        val data = HistoriskInfotrygdOppdragTestdata
        val beregning = gjeldende.beregnRevurdering(
            periode.måneder().map {
                HistoriskInfotrygdBeregningsgrunnlagForMåned(
                    måned = it,
                    bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG,
                    fradrag = emptyList(),
                )
            },
        ).shouldBeRight()
        val beregnet = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = periode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldende,
        ).shouldBeRight().oppdaterGrunnlag(beregning, saksbehandler, opprettet).shouldBeRight()
        val simulert = beregnet.simuler(
            HistoriskInfotrygdSimulering(
                beregning,
                periode,
                opprettet,
                false,
                data.simuleringsrespons(fnr, periode),
                tidligereVedtaksbeløp = periode.måneder().associateWith { data.gammeltBeløp },
            ),
            saksbehandler,
            opprettet,
        ).shouldBeRight()
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        repo.opprett(simulert, projeksjonFullført).shouldBeRight()
        val hentet = requireNotNull(repo.hent(simulert.id))
        val utenSimulering = hentet.oppdaterGrunnlag(beregning, saksbehandler, opprettet.plusUnits(1)).shouldBeRight()
        repo.lagre(utenSimulering)

        repo.hent(utenSimulering.id) shouldBe utenSimulering
        repo.hentForSak(sakId).single().id shouldBe utenSimulering.id
        repo.hent(utenSimulering.id)?.simulering shouldBe null
    }

    @ParameterizedTest
    @CsvSource("false,false,false", "false,true,false", "true,true,false", "false,false,true")
    fun `henter iverksatte månedsresultater for sak og periode`(
        rentOpphør: Boolean,
        harOpphørsmelding: Boolean,
        harPåfølgendeUtbetaling: Boolean,
    ) {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        val fnr = Fnr.generer()
        helper.sakRepo.opprettSak(
            SakInfoNy(
                sakId = sakId,
                fnr = fnr,
                type = Sakstype.ALDER,
            ),
        )
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val tjuetjue = 2020
        val januar = januar(tjuetjue)
        val februar = februar(tjuetjue)
        val revurdering = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = januar,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = GjeldendeHistoriskInfotrygdVedtaksdata(
                importId = importId,
                periode = januar,
                tidslinje = linkedMapOf(
                    januar to ingenYtelse(importId, januar),
                ),
            ),
        ).shouldBeRight()
        repo.opprett(revurdering, projeksjonFullført).shouldBeRight()
        val førsteOpphørslinje = UUID30.randomUUID()
        val sisteOpphørslinje = UUID30.randomUUID()
        val vedtak = HistoriskInfotrygdRevurderingsvedtak(
            id = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            revurderingId = revurdering.id,
            sakId = sakId,
            utbetalingId = UUID30.fromString("7979ab18-578a-4877-b5ce-03aa9c"),
            iverksatt = opprettet.plusUnits(1),
            attestant = NavIdentBruker.Attestant("A123456"),
            beregning = if (rentOpphør) {
                HistoriskInfotrygdOppdragTestdata.beregning(periode = januar, opphør = true)
            } else {
                HistoriskInfotrygdBeregning(
                    månedsresultater = linkedMapOf(
                        januar to HistoriskInfotrygdRevurdertMånedsresultat.Ytelse(
                            måned = januar,
                            opprinneligStønadId = stønadId,
                            opprinneligVedtakId = vedtakId,
                            oppdragId = "oppdrag-1",
                            bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.ENSLIG,
                            sats = BigDecimal(10_000),
                            fradrag = emptyList(),
                            benyttetRegel = Regelspesifiseringer.REGEL_HISTORISK_INFOTRYGD_YTELSE
                                .benyttRegelspesifisering("Test"),
                        ),
                    ),
                )
            },
            opphørsmelding = if (harOpphørsmelding) {
                Utbetalingsrequest(
                    """
                    <Oppdrag>
                        <oppdrag-110>
                            <oppdrags-linje-150><delytelseId>$førsteOpphørslinje</delytelseId></oppdrags-linje-150>
                            <oppdrags-linje-150><delytelseId>$sisteOpphørslinje</delytelseId></oppdrags-linje-150>
                        </oppdrag-110>
                    </Oppdrag>
                    """.trimIndent(),
                )
            } else {
                null
            },
        )

        val tilAttestering = revurdering.copy(status = HistoriskInfotrygdRevurderingStatus.TIL_ATTESTERING)
        val iverksatt = tilAttestering.copy(
            status = HistoriskInfotrygdRevurderingStatus.IVERKSATT,
            oppdatert = vedtak.iverksatt,
            attesteringer = listOf(
                HistoriskInfotrygdAttestering.Godkjent(vedtak.attestant, vedtak.iverksatt),
            ),
        )
        helper.sessionFactory.withTransactionContext { tx ->
            repo.låsSakForIverksettelse(sakId, tx)
            repo.lagreIverksettelse(iverksatt, tilAttestering.status, revurdering.oppdatert, tx) shouldBe false
        }
        repo.hent(revurdering.id) shouldBe revurdering
        repo.lagre(tilAttestering)

        val avbrudd = IllegalStateException("Iverksettelse avbrutt")
        val kastet = assertThrows<IllegalStateException> {
            helper.sessionFactory.withTransactionContext { tx ->
                repo.låsSakForIverksettelse(sakId, tx)
                repo.lagreIverksettelse(iverksatt, tilAttestering.status, tilAttestering.oppdatert, tx) shouldBe true
                repo.lagreVedtak(vedtak, tx)
                repo.finnesVedtakForRevurdering(revurdering.id, tx) shouldBe true
                throw avbrudd
            }
        }
        kastet shouldBe avbrudd
        repo.hent(revurdering.id) shouldBe tilAttestering
        repo.hentForSak(sakId).single().vedtak shouldBe null
        repo.finnesVedtakForRevurdering(revurdering.id) shouldBe false
        repo.finnesOpphørsmeldingForSak(sakId) shouldBe false

        helper.sessionFactory.withTransactionContext { tx ->
            repo.låsSakForIverksettelse(sakId, tx)
            repo.lagreIverksettelse(iverksatt, tilAttestering.status, iverksatt.oppdatert, tx) shouldBe false
            repo.lagreIverksettelse(iverksatt, tilAttestering.status, tilAttestering.oppdatert, tx) shouldBe true
            repo.lagreVedtak(vedtak, tx)
            repo.finnesOpphørsmeldingForSak(sakId, tx) shouldBe harOpphørsmelding
        }
        repo.hent(revurdering.id) shouldBe iverksatt
        repo.hentForSak(sakId).single().vedtak shouldBe HistoriskInfotrygdRevurderingOversiktsrad.Vedtaksreferanse(
            id = vedtak.id,
            iverksatt = vedtak.iverksatt,
            beregningsutfall = if (rentOpphør) {
                HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall.OPPHØR
            } else {
                HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall.YTELSE
            },
        )
        repo.finnesVedtakForRevurdering(revurdering.id) shouldBe true
        repo.finnesOpphørsmelding(sakId, vedtak.utbetalingId) shouldBe harOpphørsmelding
        repo.hentUkvitterteOpphørsmeldingerForLokalKvittering() shouldBe listOfNotNull(vedtak.opphørsmelding?.value)
        val forventetFørKvittering = if (rentOpphør) Utbetalinger.Kvitteringsfeil.AvventerKvittering.left() else null.right()
        repo.hentSisteOpphørslinjeMedOkKvittering(sakId) shouldBe forventetFørKvittering

        fun lagreKvittering(status: Kvittering.Utbetalingsstatus, versjon: Hendelsesversjon) {
            val råKvittering = råUtbetalingskvitteringhendelse(utbetalingId = vedtak.utbetalingId)
            helper.utbetalingskvitteringrepo.lagreRåKvitteringHendelse(råKvittering, jmsHendelseMetadata())
            val kvittering = utbetalingskvitteringPåSakHendelse(
                sakId = sakId,
                utbetalingId = vedtak.utbetalingId,
                tidligereHendelseId = råKvittering.hendelseId,
                originalKvittering = råKvittering.originalKvittering,
                utbetalingsstatus = status,
                versjon = versjon,
            )
            helper.utbetalingskvitteringrepo.lagreUtbetalingskvitteringPåSakHendelse(kvittering, defaultHendelseMetadata())
        }

        val forventetOpphørslinje = sisteOpphørslinje.takeIf { rentOpphør }.right()
        var versjon = Hendelsesversjon.ny()
        lagreKvittering(Kvittering.Utbetalingsstatus.OK, versjon++)
        repo.hentUkvitterteOpphørsmeldingerForLokalKvittering() shouldBe emptyList()
        repo.hentSisteOpphørslinjeMedOkKvittering(sakId) shouldBe forventetOpphørslinje

        lagreKvittering(Kvittering.Utbetalingsstatus.OK_MED_VARSEL, versjon++)
        repo.hentSisteOpphørslinjeMedOkKvittering(sakId) shouldBe forventetOpphørslinje

        lagreKvittering(Kvittering.Utbetalingsstatus.FEIL, versjon)
        val forventetEtterFeil = if (rentOpphør) Utbetalinger.Kvitteringsfeil.Feilkvittering.left() else null.right()
        repo.hentSisteOpphørslinjeMedOkKvittering(sakId) shouldBe forventetEtterFeil

        helper.sessionFactory.withTransactionContext { tx ->
            repo.hentLåstForUtbetaling(vedtak.utbetalingId, tx) shouldBe iverksatt
            repo.finnesVedtaksbrev(revurdering.id, tx) shouldBe false
        }

        repo.hentIverksatteMånedsresultater(sakId, januar) shouldBe
            listOf(vedtak.tilIverksatteMånedsresultater())
        repo.hentIverksatteMånedsresultater(sakId, februar) shouldBe emptyList()

        fun nyRevurdering(valgtPeriode: Periode) = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = valgtPeriode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = GjeldendeHistoriskInfotrygdVedtaksdata(
                importId = importId,
                periode = valgtPeriode,
                tidslinje = valgtPeriode.måneder().associateWith { ingenYtelse(importId, it) },
            ),
        ).shouldBeRight()

        val konflikt = KunneIkkeOppretteHistoriskInfotrygdRevurdering.OverlapperIverksattHistoriskVedtak(januar)
        val delvisOverlapp = Periode.create(januar.fraOgMed, februar.tilOgMed)
        repo.opprett(nyRevurdering(januar), projeksjonFullført).shouldBeLeft() shouldBe konflikt
        repo.opprett(nyRevurdering(delvisOverlapp), projeksjonFullført).shouldBeLeft() shouldBe konflikt
        repo.hentForSak(sakId).map { it.id } shouldBe listOf(revurdering.id)
        repo.opprett(nyRevurdering(februar), projeksjonFullført).shouldBeRight()

        val uknyttetKvittering = råUtbetalingskvitteringhendelse(utbetalingId = vedtak.utbetalingId)
        helper.utbetalingskvitteringrepo.lagreRåKvitteringHendelse(uknyttetKvittering, jmsHendelseMetadata())

        val clock = TikkendeKlokke()
        val historiskUtbetaling = oversendtUtbetalingMedKvittering(
            id = vedtak.utbetalingId,
            periode = januar,
            fnr = fnr,
            sakId = sakId,
            clock = clock,
        ).takeUnless { rentOpphør }
        historiskUtbetaling?.let { helper.utbetalingRepo.opprettUtbetaling(it) }
        val påfølgendeUtbetaling = if (harPåfølgendeUtbetaling) {
            oversendtUtbetalingMedKvittering(
                periode = februar,
                fnr = fnr,
                sakId = sakId,
                clock = clock,
                eksisterendeUtbetalinger = Utbetalinger(listOf(requireNotNull(historiskUtbetaling))),
            ).also { helper.utbetalingRepo.opprettUtbetaling(it) }
        } else {
            null
        }

        repo.nullstillForLokalSeed() shouldBe (påfølgendeUtbetaling == null)

        if (påfølgendeUtbetaling != null) {
            repo.hent(revurdering.id) shouldBe iverksatt
            helper.utbetalingRepo.hentOversendteUtbetalinger(sakId).map { it.id } shouldBe
                listOf(vedtak.utbetalingId, påfølgendeUtbetaling.id)
            return
        }
        repo.hentForSak(sakId) shouldBe emptyList()
        helper.utbetalingRepo.hentOversendteUtbetalinger(sakId).toList() shouldBe emptyList()
        helper.utbetalingskvitteringrepo.hentUtbetalingskvitteringerPåSakHendelser(sakId).toList() shouldBe emptyList()
        helper.utbetalingskvitteringrepo.hentRåUtbetalingskvitteringhendelse(uknyttetKvittering.hendelseId) shouldBe null
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `bevarer uavrundet sats og fribeløp samt regeltre for ytelse og opphør når ektefellen er ufør flyktning`(
        opphør: Boolean,
    ) {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = Fnr.generer(), type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val måned = januar(2021)
        val tidspunkt = Tidspunkt.create(Instant.parse("2021-02-01T10:00:00Z"))
        val bosituasjon = HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING
        val satser = SatsFactoryForSupplerendeStønad().gjeldende(måned.fraOgMed)
        val sats = satser.ordinærAlder(måned).satsForMåned
        val epsFribeløp = satser.ordinærUføre(måned).satsForMåned
        val gjeldende = GjeldendeHistoriskInfotrygdVedtaksdata(
            importId = importId,
            periode = måned,
            tidslinje = linkedMapOf(måned to ingenYtelse(importId, måned)),
        )
        val revurdering = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = måned,
            saksbehandler = saksbehandler,
            tidspunkt = tidspunkt,
            gjeldendeVedtaksdata = gjeldende,
        ).shouldBeRight()
        repo.opprett(revurdering, projeksjonFullført).shouldBeRight()
        val beregning = gjeldende.beregnRevurdering(
            grunnlag = listOf(
                HistoriskInfotrygdBeregningsgrunnlagForMåned(
                    måned = måned,
                    bosituasjon = bosituasjon,
                    fradrag = listOf(
                        FradragForMåned(
                            fradragstype = Fradragstype.Arbeidsinntekt,
                            månedsbeløp = if (opphør) 40_000.0 else 100.6,
                            måned = måned,
                            tilhører = FradragTilhører.BRUKER,
                        ),
                        FradragForMåned(
                            fradragstype = Fradragstype.Arbeidsinntekt,
                            månedsbeløp = 20_000.0,
                            måned = måned,
                            tilhører = FradragTilhører.EPS,
                        ),
                    ),
                ),
            ),
            satsFactory = satser,
        ).shouldBeRight()
        val oppdatert = revurdering.oppdaterGrunnlag(
            beregning = beregning,
            saksbehandler = saksbehandler,
            tidspunkt = tidspunkt.plusUnits(1),
        ).shouldBeRight()

        repo.lagre(oppdatert)
        val hentet = requireNotNull(repo.hent(revurdering.id))
        hentet shouldBe oppdatert
        val resultat = requireNotNull(hentet.beregning).månedsresultater.getValue(måned)
        resultat.bosituasjon shouldBe bosituasjon
        resultat.sats shouldBe sats
        resultat.epsFribeløp shouldBe epsFribeløp
        (sats.compareTo(epsFribeløp) != 0) shouldBe true
        (sats.stripTrailingZeros().scale() > 0) shouldBe true
        (epsFribeløp.stripTrailingZeros().scale() > 0) shouldBe true
        resultat.epsFradrag.compareTo(BigDecimal("743.31")) shouldBe 0
        resultat.fradrag shouldBe beregning.månedsresultater.getValue(måned).fradrag
        resultat.benyttetRegel shouldBe beregning.månedsresultater.getValue(måned).benyttetRegel
        if (opphør) {
            resultat as HistoriskInfotrygdRevurdertMånedsresultat.Opphør
            resultat.opphørsgrunn shouldBe Opphørsgrunn.FOR_HØY_INNTEKT
            resultat.manueltOpphør shouldBe false
        } else {
            resultat as HistoriskInfotrygdRevurdertMånedsresultat.Ytelse
            resultat.beløp shouldBe BigDecimal("13966")
        }

        val vedtak = HistoriskInfotrygdRevurderingsvedtak(
            id = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
            revurderingId = revurdering.id,
            sakId = sakId,
            utbetalingId = UUID30.fromString("7979ab18-578a-4877-b5ce-03aa9c"),
            iverksatt = tidspunkt.plusUnits(2),
            attestant = NavIdentBruker.Attestant("A123456"),
            beregning = beregning,
        )
        repo.lagreVedtak(vedtak)
        repo.hentIverksatteMånedsresultater(sakId, måned) shouldBe
            listOf(vedtak.tilIverksatteMånedsresultater())
    }

    @Test
    fun `historisk forhåndsvarsel lagres med egen referanse og finnes bare via historisk oppslag`() {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        helper.sakRepo.opprettSak(SakInfoNy(sakId, Fnr.generer(), Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val revurdering = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = periode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = gjeldendeVedtaksdata(importId),
        ).shouldBeRight()
        repo.opprett(revurdering, projeksjonFullført).shouldBeRight()
        val dokumentRepo = helper.databaseRepos.dokumentRepo
        val metadata = Dokument.Metadata(
            sakId = sakId,
            historiskRevurderingId = revurdering.id.value,
        )
        val dokument = dokumentUtenMetadataInformasjonViktig().copy(
            brevtype = Brevtype.FORHANDSVARSEL,
        ).leggTilMetadata(metadata)
        dokumentRepo.lagre(dokument)

        dokumentRepo.hentDokument(dokument.id)!!.metadata shouldBe metadata
        dokumentRepo.hentForRevurdering(revurdering.id.value) shouldBe emptyList()
        dokumentRepo.hentForHistoriskRevurdering(revurdering.id.value).map { it.id } shouldBe listOf(dokument.id)
        dokumentRepo.hentForSak(sakId).map { it.id } shouldBe listOf(dokument.id)

        val dokumentMedFeilReferanse = dokument.copy(
            id = UUID.randomUUID(),
            metadata = Dokument.Metadata(sakId = sakId, revurderingId = revurdering.id.value),
        )
        val fremmednøkkelbrudd = "23503"
        assertThrows<PSQLException> {
            dokumentRepo.lagre(dokumentMedFeilReferanse)
        }.sqlState shouldBe fremmednøkkelbrudd
        dokumentRepo.hentDokument(dokumentMedFeilReferanse.id) shouldBe null

        val ukjentHistoriskRevurderingId = UUID.randomUUID()
        val dokumentUtenBehandling = dokument.copy(
            id = UUID.randomUUID(),
            metadata = metadata.copy(historiskRevurderingId = ukjentHistoriskRevurderingId),
        )
        assertThrows<PSQLException> {
            dokumentRepo.lagre(dokumentUtenBehandling)
        }.sqlState shouldBe fremmednøkkelbrudd
        dokumentRepo.hentDokument(dokumentUtenBehandling.id) shouldBe null

        repo.nullstillForLokalSeed() shouldBe true
        dokumentRepo.hentForSak(sakId) shouldBe emptyList()
        repo.hent(revurdering.id) shouldBe null
    }

    @Test
    fun `oppsummerer vedtak om ytelse og opphør uten brev fra lagrede resultater`() {
        val helper = TestDataHelper(dataSource)
        val sakId = UUID.randomUUID()
        helper.sakRepo.opprettSak(SakInfoNy(sakId = sakId, fnr = Fnr.generer(), type = Sakstype.ALDER))
        val (importId, projeksjonFullført) = fullførtProjeksjon(helper)
        val repo = HistoriskInfotrygdRevurderingPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val attestant = NavIdentBruker.Attestant("A123456")
        val attestering = HistoriskInfotrygdAttestering.Godkjent(attestant, opprettet.plusUnits(1))
        val iverksatt = attestering.tidspunkt.plusUnits(1)
        val lagretBeløp = BigDecimal(8_000)

        fun opprettBehandling(valgtPeriode: Periode) = HistoriskInfotrygdRevurdering.opprett(
            sakId = sakId,
            importId = importId,
            periode = valgtPeriode,
            saksbehandler = saksbehandler,
            tidspunkt = opprettet,
            gjeldendeVedtaksdata = GjeldendeHistoriskInfotrygdVedtaksdata(
                importId = importId,
                periode = valgtPeriode,
                tidslinje = valgtPeriode.måneder().associateWith { ingenYtelse(importId, it) },
            ),
        ).shouldBeRight().let { repo.opprett(it, projeksjonFullført).shouldBeRight() }

        fun lagreVedtak(
            behandling: HistoriskInfotrygdRevurdering,
            beregning: HistoriskInfotrygdBeregning,
            tidspunkt: Tidspunkt,
        ): HistoriskInfotrygdRevurderingsvedtak {
            val vedtak = HistoriskInfotrygdRevurderingsvedtak(
                id = HistoriskInfotrygdRevurderingsvedtakId(UUID.randomUUID()),
                revurderingId = behandling.id,
                sakId = sakId,
                utbetalingId = UUID30.randomUUID(),
                iverksatt = tidspunkt,
                attestant = attestant,
                beregning = beregning,
            )
            helper.sessionFactory.withTransactionContext { tx ->
                repo.lagreIverksettelse(
                    iverksatt = behandling.copy(
                        status = HistoriskInfotrygdRevurderingStatus.IVERKSATT,
                        oppdatert = tidspunkt,
                        attesteringer = listOf(attestering),
                    ),
                    forventetStatus = behandling.status,
                    forventetOppdatert = behandling.oppdatert,
                    transaksjon = tx,
                ) shouldBe true
                repo.lagreVedtak(vedtak, tx)
                repo.finnesVedtaksbrev(behandling.id, tx) shouldBe false
            }
            return vedtak
        }

        val eldreBehandling = opprettBehandling(periode)
        val beregning = HistoriskInfotrygdOppdragTestdata.beregning(periode = periode)
        val eldreBeregning = beregning.copy(
            månedsresultater = beregning.månedsresultater.mapValues { (måned, resultat) ->
                if (måned == januar) {
                    (resultat as HistoriskInfotrygdRevurdertMånedsresultat.Ytelse).copy(
                        benyttetRegel = Regelspesifiseringer.REGEL_HISTORISK_INFOTRYGD_YTELSE
                            .benyttRegelspesifisering(lagretBeløp.toPlainString()),
                    )
                } else {
                    resultat
                }
            },
        )
        val eldreVedtak = lagreVedtak(eldreBehandling, eldreBeregning, iverksatt)
        val eldreOppsummering = requireNotNull(repo.hentVedtaksoppsummering(eldreVedtak.id))
        eldreOppsummering.revurderingId shouldBe eldreBehandling.id
        eldreOppsummering.sakId shouldBe sakId
        eldreOppsummering.saksbehandler shouldBe saksbehandler
        eldreOppsummering.attestering shouldBe attestering
        eldreOppsummering.iverksatt shouldBe iverksatt
        eldreOppsummering.måneder.map { it.måned } shouldBe listOf(januar, februar)
        eldreOppsummering.måneder.map { it.vedtattStønad } shouldBe listOf(lagretBeløp, null)

        val opphørsperiode = mars(år)
        val nyereBehandling = opprettBehandling(opphørsperiode)
        repo.hentVedtaksoppsummering(HistoriskInfotrygdRevurderingsvedtakId(nyereBehandling.id.value)) shouldBe null
        val opphørsberegning = HistoriskInfotrygdOppdragTestdata.beregning(periode = opphørsperiode, opphør = true)
        val nyereVedtak = lagreVedtak(nyereBehandling, opphørsberegning, iverksatt.plusUnits(1))
        val nyereOppsummering = requireNotNull(repo.hentVedtaksoppsummering(nyereVedtak.id))
        nyereOppsummering.måneder.first().vedtattStønad shouldBe BigDecimal.ZERO
        nyereOppsummering.måneder.first().opphørsgrunn shouldBe Opphørsgrunn.MANGLENDE_DOKUMENTASJON
        repo.hentVedtaksoppsummering(eldreVedtak.id) shouldBe eldreOppsummering
    }

    private fun fullførtProjeksjon(helper: TestDataHelper): Pair<UUID, Tidspunkt> {
        val importRepo = HistoriskImportPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        val historiskImport = importRepo.opprettImport(
            listOf(NyHistoriskTabellimport(InfotrygdTabeller.T_STONAD, 0, listOf("STONAD_ID"))),
        )
        importRepo.fullførImport(historiskImport.id)
        return HistoriskAlderProjeksjonPostgresRepo(helper.sessionFactory, helper.dbMetrics)
            .let { repo ->
                val startet = repo.startProjeksjon(historiskImport.id)
                repo.fullførProjeksjon(historiskImport.id, startet, antallStønader = 0)
                historiskImport.id to requireNotNull(repo.hentProjeksjon(historiskImport.id)?.fullført)
            }
    }

    private fun gjeldendeVedtaksdata(importId: UUID) = GjeldendeHistoriskInfotrygdVedtaksdata(
        importId = importId,
        periode = periode,
        tidslinje = linkedMapOf(
            januar to ingenYtelse(importId, januar),
            februar to ingenYtelse(importId, februar),
        ),
    )

    private fun ingenYtelse(
        importId: UUID,
        måned: no.nav.su.se.bakover.common.tid.periode.Måned,
    ) = GjeldendeHistoriskInfotrygdMånedsdata.IngenYtelse(
        måned = måned,
        kilde = HistoriskInfotrygdMånedskilde.OriginalProjeksjon(importId),
        opprinneligStønadId = stønadId,
        opprinneligVedtakId = vedtakId,
    )

    private companion object {
        val år = 2020
        val januar = januar(år)
        val februar = februar(år)
        val stønadId = HistoriskStønadId(1)
        val vedtakId = HistoriskVedtakId(2)
        val periode: Periode = Periode.create(januar.fraOgMed, februar.tilOgMed)
        val opprettet: Tidspunkt = Tidspunkt.create(Instant.parse("2020-03-01T10:00:00Z"))
        val saksbehandler = NavIdentBruker.Saksbehandler("S123456")
    }
}
