package no.nav.su.se.bakover.web.services.fradragssjekken

import arrow.core.nonEmptyListOf
import arrow.core.right
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.client.aap.AapApiInternClient
import no.nav.su.se.bakover.client.pesys.AlderBeregningsperiode
import no.nav.su.se.bakover.client.pesys.AlderBeregningsperioderPerPerson
import no.nav.su.se.bakover.client.pesys.PesysClient
import no.nav.su.se.bakover.client.pesys.ResponseDtoAlder
import no.nav.su.se.bakover.common.domain.Stønadsperiode
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.vedtak.GjeldendeVedtaksdata
import no.nav.su.se.bakover.test.defaultMock
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.nySakAlder
import no.nav.su.se.bakover.test.oppgave.nyOppgaveHttpKallResponse
import no.nav.su.se.bakover.test.sakInfo
import no.nav.su.se.bakover.test.shouldBeType
import no.nav.su.se.bakover.test.utbetaling.utbetalingerNy
import no.nav.su.se.bakover.test.utbetaling.utbetalingerOpphør
import no.nav.su.se.bakover.test.utbetaling.utbetalingerReaktivering
import no.nav.su.se.bakover.test.utbetaling.utbetalingerStans
import no.nav.su.se.bakover.test.vedtakSøknadsbehandlingIverksattInnvilget
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.UUID

internal class FradragsjobbenServiceTest {

    @Test
    fun `kan ikke kjøre fradragssjekk for fortiden`() {
        val service = lagService()
        val tidligereMaaned: Måned = Måned.now(fixedClock).minusMonths(1L)

        service.validerKjøringForMåned(tidligereMaaned) shouldBe FradragsSjekkFeil.DatoErTilbakeITid
    }

    @Test
    fun `kan ikke kjøre fradragssjekk for fremtiden`() {
        val service = lagService()
        val nesteMaaned: Måned = Måned.now(fixedClock).plusMonths(1L)

        service.validerKjøringForMåned(nesteMaaned) shouldBe FradragsSjekkFeil.DatoErFremITid
    }

    @Test
    fun `kan kjøre fradragssjekk for inneværende måned`() {
        val naaVærendeMåned: Måned = Måned.now(fixedClock)

        val service = lagService(
            fradragssjekkRunPostgresRepo = mock {
                on { harOrdinaerKjoringForMåned(naaVærendeMåned) } doReturn false
            },
        )

        service.validerKjøringForMåned(naaVærendeMåned) shouldBe null
    }

    @Test
    fun `kan ikke kjøre fradragssjekk for inneværende måned hvis vanlig kjøring er gjort`() {
        val naaVærendeMåned: Måned = Måned.now(fixedClock)

        val service = lagService(
            fradragssjekkRunPostgresRepo = mock {
                on { harOrdinaerKjoringForMåned(naaVærendeMåned) } doReturn true
            },
        )
        service.validerKjøringForMåned(naaVærendeMåned) shouldBe FradragsSjekkFeil.AlleredeKjørtForMåned
    }

    @Test
    fun `kjørFradragssjekkForMåned kjører ikke tilbake i tid`() {
        val service = lagService()
        val tidligereMaaned: Måned = Måned.now(fixedClock).minusMonths(1L)

        service.kjørFradragssjekkForMånedMedValidering(
            tidligereMaaned,
            dryRun = false,
        ) shouldBeLeft FradragsSjekkFeil.DatoErTilbakeITid
    }

    @Test
    fun `kjørFradragssjekkForMåned feiler for fremtidig måned`() {
        val service = lagService()
        val nesteMaaned: Måned = Måned.now(fixedClock).plusMonths(1L)

        service.kjørFradragssjekkForMånedMedValidering(
            nesteMaaned,
            dryRun = false,
        ) shouldBeLeft FradragsSjekkFeil.DatoErFremITid
    }

    @Test
    fun `kjørFradragssjekkForMåned feiler hvis allerede kjørt for inneværende måned`() {
        val naaVærendeMåned: Måned = Måned.now(fixedClock)
        val service = lagService(
            fradragssjekkRunPostgresRepo = mock {
                on { harOrdinaerKjoringForMåned(naaVærendeMåned) } doReturn true
            },
        )

        service.kjørFradragssjekkForMånedMedValidering(
            naaVærendeMåned,
            dryRun = false,
        ) shouldBeLeft FradragsSjekkFeil.AlleredeKjørtForMåned
    }

    @Test
    fun `hentSakerMedLøpendeUtbetalingForMåned returnerer tom liste når saker er tom`() {
        val utbetalingsRepo = defaultMock<økonomi.domain.utbetaling.UtbetalingRepo>()
        val service = lagService(utbetalingsRepo = utbetalingsRepo)

        service.hentSakerMedLøpendeUtbetalingForMåned(
            saker = emptyList(),
            måned = Måned.now(fixedClock),
        ) shouldBe emptyList()

        verifyNoInteractions(utbetalingsRepo)
    }

    @Test
    fun `hentSakerMedLøpendeUtbetalingForMåned inkluderer kun saker med ny eller reaktivering`() {
        val måned = Måned.now(fixedClock)
        val sakMedNy = sakInfo(sakId = UUID.randomUUID())
        val sakMedReaktivering = sakInfo(sakId = UUID.randomUUID())
        val sakMedOpphør = sakInfo(sakId = UUID.randomUUID())
        val sakMedStans = sakInfo(sakId = UUID.randomUUID())
        val sakUtenGjeldendeUtbetaling = sakInfo(sakId = UUID.randomUUID())
        val saker = listOf(sakMedNy, sakMedReaktivering, sakMedOpphør, sakMedStans, sakUtenGjeldendeUtbetaling)

        val gjeldendeMånedsutbetaling = 5000
        val service = lagService(
            utbetalingsRepo = mock {
                on { hentOversendteUtbetalingerForSakIder(saker.map { it.sakId }) } doReturn mapOf(
                    sakMedNy.sakId to utbetalingerNy(sakId = sakMedNy.sakId, periode = måned, beløp = gjeldendeMånedsutbetaling),
                    sakMedReaktivering.sakId to utbetalingerReaktivering(
                        sakId = sakMedReaktivering.sakId,
                        nyPeriode = måned,
                        stansFraOgMed = måned.fraOgMed,
                        reaktiveringFraOgMed = måned.fraOgMed,
                    ),
                    sakMedOpphør.sakId to utbetalingerOpphør(
                        sakId = sakMedOpphør.sakId,
                        nyPeriode = måned,
                        opphørsperiode = måned,
                    ),
                    sakMedStans.sakId to utbetalingerStans(
                        sakId = sakMedStans.sakId,
                        nyPeriode = måned,
                        stansFraOgMed = måned.fraOgMed,
                    ),
                    sakUtenGjeldendeUtbetaling.sakId to utbetalingerNy(
                        beløp = gjeldendeMånedsutbetaling,
                        sakId = sakUtenGjeldendeUtbetaling.sakId,
                        periode = måned.minusMonths(1L),
                    ),
                )
            },
        )

        service.hentSakerMedLøpendeUtbetalingForMåned(
            saker = saker,
            måned = måned,
        ) shouldContainExactly listOf(
            LøpendeSakForMåned(
                sak = sakMedNy,
                gjeldendeMånedsutbetaling = gjeldendeMånedsutbetaling,
            ),
            LøpendeSakForMåned(
                sak = sakMedReaktivering,
                gjeldendeMånedsutbetaling = gjeldendeMånedsutbetaling,
            ),
        )
    }

    @Test
    fun `hentSakerMedOppgaveForrigeMåned sjekker at forrige måneds saker med oppgave  blir returnert`() {
        val måned = februar(2026)
        val saker = listOf(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())
        val sakerMedOppgaveForrigeMåned = setOf(UUID.randomUUID(), UUID.randomUUID())
        val fradragssjekkRunPostgresRepo = mock<FradragssjekkRunPostgresRepo> {
            on {
                hentSakIderMedOppgaveOpprettetForMåned(
                    sakIder = saker,
                    måned = måned.minusMonths(1),
                )
            } doReturn sakerMedOppgaveForrigeMåned
        }
        val service = lagService(fradragssjekkRunPostgresRepo = fradragssjekkRunPostgresRepo)

        service.hentSakerMedOppgaveForrigeMåned(
            saker = saker,
            dryRun = false,
            måned = måned,
        ) shouldBe sakerMedOppgaveForrigeMåned

        verify(fradragssjekkRunPostgresRepo).hentSakIderMedOppgaveOpprettetForMåned(
            sakIder = saker,
            måned = måned.minusMonths(1),
        )
    }

    @Test
    fun `hentSakerMedOppgaveForrigeMåned returnerer ingen ignorerbare saker for dry-run og tom liste`() {
        val fradragssjekkRunPostgresRepo = mock<FradragssjekkRunPostgresRepo>()
        val service = lagService(fradragssjekkRunPostgresRepo = fradragssjekkRunPostgresRepo)
        val saker = listOf(UUID.randomUUID(), UUID.randomUUID())

        service.hentSakerMedOppgaveForrigeMåned(
            saker = saker,
            dryRun = true,
            måned = februar(2026),
        ) shouldBe emptySet()

        service.hentSakerMedOppgaveForrigeMåned(
            saker = emptyList(),
            dryRun = false,
            måned = februar(2026),
        ) shouldBe emptySet()
        verifyNoInteractions(fradragssjekkRunPostgresRepo)
    }

    @Test
    fun `hopper over saker med oppgave denne måneden i ett batchoppslag etter kontrollen for forrige måned`() {
        val måned = Måned.now(fixedClock)
        val forrigeMåned = måned.minusMonths(1)
        val sakstype = Sakstype.ALDER
        val sakMedOppgaveForrigeMåned = sakInfo(sakId = UUID.randomUUID(), type = sakstype)
        val sakerMedOppgaveDenneMåneden = List(2) { sakInfo(sakId = UUID.randomUUID(), type = sakstype) }
        val saker = listOf(sakMedOppgaveForrigeMåned) + sakerMedOppgaveDenneMåneden
        val sakIder = saker.map { it.sakId }
        val aktuelleSakIder = sakerMedOppgaveDenneMåneden.map { it.sakId }
        val gjeldendeMånedsutbetaling = 5000
        val gjeldendeVedtaksdataPerSak = saker.associate { sak ->
            val (_, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget(
                clock = fixedClock,
                stønadsperiode = Stønadsperiode.create(måned),
                sakOgSøknad = nySakAlder(clock = fixedClock, sakInfo = sak),
            )
            sak.sakId to GjeldendeVedtaksdata(
                periode = måned,
                vedtakListe = nonEmptyListOf(vedtak),
                clock = fixedClock,
            )
        }
        val fradragssjekkRunPostgresRepo = mock<FradragssjekkRunPostgresRepo> {
            on { harOrdinaerKjoringForMåned(måned) } doReturn false
            on {
                hentSakIderMedOppgaveOpprettetForMåned(sakIder, forrigeMåned)
            } doReturn setOf(sakMedOppgaveForrigeMåned.sakId)
            on {
                hentSakIderMedOppgaveOpprettetForMåned(aktuelleSakIder, måned)
            } doReturn aktuelleSakIder.toSet()
        }
        val aapKlient = defaultMock<AapApiInternClient>()
        val pesysKlient = defaultMock<PesysClient>()
        val oppgaveoppretter = defaultMock<FradragssjekkOppgaveoppretter>()
        val service = lagService(
            fradragssjekkRunPostgresRepo = fradragssjekkRunPostgresRepo,
            utbetalingsRepo = mock {
                on { hentOversendteUtbetalingerForSakIder(sakIder) } doReturn saker.associate { sak ->
                    sak.sakId to utbetalingerNy(
                        clock = fixedClock,
                        sakId = sak.sakId,
                        periode = måned,
                        beløp = gjeldendeMånedsutbetaling,
                    )
                }
            },
            fradragssjekkOppgaveoppretter = oppgaveoppretter,
            sakService = mock {
                on { hentSakIdSaksnummerOgFnrForAlleSakerNyesteFørst() } doReturn saker
                saker.forEach { sak ->
                    on { hentGjeldendeVedtaksdata(sak.sakId, måned) } doReturn gjeldendeVedtaksdataPerSak.getValue(sak.sakId).right()
                }
            },
            aapKlient = aapKlient,
            pesysKlient = pesysKlient,
        )

        service.kjørFradragssjekkForMånedMedValidering(måned) shouldBeRight Unit

        verify(fradragssjekkRunPostgresRepo).hentSakIderMedOppgaveOpprettetForMåned(aktuelleSakIder, måned)
        verifyNoInteractions(aapKlient, pesysKlient, oppgaveoppretter)
    }

    @Test
    fun `lagrer opprettede oppgaver før neste oppgave og batchlagrer bare øvrige resultater`() {
        val måned = Måned.now(fixedClock)
        val saker = List(3) { sakInfo(sakId = UUID.randomUUID(), fnr = Fnr.generer(), type = Sakstype.ALDER) }
        val førsteSvar = nyOppgaveHttpKallResponse(oppgaveId = OppgaveId("101"))
        val andreSvar = nyOppgaveHttpKallResponse(oppgaveId = OppgaveId("102"))
        val oppgaveoppretter = mock<FradragssjekkOppgaveoppretter>()
        whenever(oppgaveoppretter.opprett(any(), any())).thenReturn(førsteSvar.right(), andreSvar.right())
        val repo = mock<FradragssjekkRunPostgresRepo>()
        val service = lagServiceMedLøpendeAlderssaker(
            saker = saker,
            måned = måned,
            repo = repo,
            oppgaveoppretter = oppgaveoppretter,
            sakerMedEksternPensjon = saker.take(2),
        )
        val resultaterCaptor = argumentCaptor<List<FradragssjekkSakResultat>>()
        val kjøringIdCaptor = argumentCaptor<UUID>()
        val kjøringCaptor = argumentCaptor<FradragssjekkKjøring>()
        val oppsummeringCaptor = argumentCaptor<FradragssjekkOppsummering>()
        val nøkkelord = setOf(NøkkelOrd.FRADRAGSSJEKK)
        val opprettet = fixedClock.instant()

        service.kjørFradragssjekkForMånedMedValidering(måned).shouldBeRight()

        verify(repo, times(3)).lagreSaksresultater(resultaterCaptor.capture(), eq(måned), kjøringIdCaptor.capture(), eq(opprettet))
        inOrder(oppgaveoppretter, repo) {
            verify(oppgaveoppretter).opprett(argThat { fnr == saker[0].fnr }, eq(nøkkelord))
            verify(repo).lagreSaksresultater(eq(resultaterCaptor.allValues[0]), eq(måned), any(), eq(opprettet))
            verify(oppgaveoppretter).opprett(argThat { fnr == saker[1].fnr }, eq(nøkkelord))
            verify(repo).lagreSaksresultater(eq(resultaterCaptor.allValues[1]), eq(måned), any(), eq(opprettet))
            verify(repo).lagreSaksresultater(eq(resultaterCaptor.allValues[2]), eq(måned), any(), eq(opprettet))
            verify(repo).lagreKjoring(kjøringCaptor.capture(), oppsummeringCaptor.capture())
        }
        val førsteResultat = resultaterCaptor.allValues[0].single()
            .shouldBeType<FradragssjekkSakResultat.OppgaveOpprettet>()
        førsteResultat.sakId shouldBe saker[0].sakId
        førsteResultat.opprettetOppgave.oppgaveId shouldBe førsteSvar.oppgaveId
        val andreResultat = resultaterCaptor.allValues[1].single()
            .shouldBeType<FradragssjekkSakResultat.OppgaveOpprettet>()
        andreResultat.sakId shouldBe saker[1].sakId
        andreResultat.opprettetOppgave.oppgaveId shouldBe andreSvar.oppgaveId
        val øvrigResultat = resultaterCaptor.allValues[2].single()
            .shouldBeType<FradragssjekkSakResultat.IngenAvvik>()
        øvrigResultat.sakId shouldBe saker[2].sakId
        kjøringIdCaptor.allValues.toSet() shouldBe setOf(kjøringCaptor.firstValue.id)
        kjøringCaptor.firstValue.status shouldBe FradragssjekkKjøringStatus.FULLFØRT
        oppsummeringCaptor.firstValue.antallOppgaver shouldBe 2
        oppsummeringCaptor.firstValue.nøkkeltall shouldBe mapOf(
            FradragssjekkSakStatus.OPPGAVE_OPPRETTET to 2,
            FradragssjekkSakStatus.INGEN_AVVIK to 1,
        )
    }

    @Test
    fun `batchlagrer prøvekjøringsresultater uten å opprette oppgaver`() {
        val måned = Måned.now(fixedClock)
        val saker = List(2) { sakInfo(sakId = UUID.randomUUID(), fnr = Fnr.generer(), type = Sakstype.ALDER) }
        val repo = mock<FradragssjekkRunPostgresRepo>()
        val oppgaveoppretter = mock<FradragssjekkOppgaveoppretter>()
        val service = lagServiceMedLøpendeAlderssaker(saker, måned, repo, oppgaveoppretter)
        val resultaterCaptor = argumentCaptor<List<FradragssjekkSakResultat>>()

        service.kjørFradragssjekkForMånedMedValidering(måned, dryRun = true).shouldBeRight()

        verify(repo).lagreSaksresultater(resultaterCaptor.capture(), eq(måned), any(), eq(fixedClock.instant()))
        resultaterCaptor.firstValue.map {
            it.shouldBeType<FradragssjekkSakResultat.OppgaveIkkeOpprettetDryRun>().sakId
        } shouldContainExactly saker.map { it.sakId }
        verifyNoInteractions(oppgaveoppretter)
    }

    @Test
    fun `avbryter før neste oppgave når lagring av opprettet oppgave feiler`() {
        val måned = Måned.now(fixedClock)
        val saker = List(2) { sakInfo(sakId = UUID.randomUUID(), fnr = Fnr.generer(), type = Sakstype.ALDER) }
        val oppgaveoppretter = mock<FradragssjekkOppgaveoppretter> {
            on { opprett(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
        }
        val repo = mock<FradragssjekkRunPostgresRepo>()
        val lagringsfeil = IllegalStateException("Kunne ikke lagre oppgaveresultatet")
        doThrow(lagringsfeil).whenever(repo).lagreSaksresultater(any(), any(), any(), any())
        val service = lagServiceMedLøpendeAlderssaker(saker, måned, repo, oppgaveoppretter)

        shouldThrow<IllegalStateException> {
            service.kjørFradragssjekkForMånedMedValidering(måned)
        } shouldBe lagringsfeil

        verify(oppgaveoppretter).opprett(any(), any())
        verify(repo).lagreSaksresultater(
            argThat { single().status == FradragssjekkSakStatus.OPPGAVE_OPPRETTET },
            eq(måned),
            any(),
            eq(fixedClock.instant()),
        )
        verify(repo).lagreKjoring(argThat { status == FradragssjekkKjøringStatus.FEILET }, any())
    }

    private fun lagServiceMedLøpendeAlderssaker(
        saker: List<SakInfo>,
        måned: Måned,
        repo: FradragssjekkRunPostgresRepo,
        oppgaveoppretter: FradragssjekkOppgaveoppretter,
        sakerMedEksternPensjon: List<SakInfo> = saker,
    ): FradragsjobbenServiceImpl {
        val sakIder = saker.map { it.sakId }
        whenever(repo.hentSakIderMedOppgaveOpprettetForMåned(eq(sakIder), any())).thenReturn(emptySet())
        val gjeldendeVedtaksdataPerSak = saker.associate { sak ->
            val (_, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget(
                clock = fixedClock,
                stønadsperiode = Stønadsperiode.create(måned),
                sakOgSøknad = nySakAlder(clock = fixedClock, sakInfo = sak),
            )
            sak.sakId to GjeldendeVedtaksdata(
                periode = måned,
                vedtakListe = nonEmptyListOf(vedtak),
                clock = fixedClock,
            )
        }
        val gjeldendeMånedsutbetaling = 5000
        val pesysSvar = ResponseDtoAlder(
            resultat = sakerMedEksternPensjon.map { sak ->
                AlderBeregningsperioderPerPerson(
                    fnr = sak.fnr.toString(),
                    perioder = listOf(
                        AlderBeregningsperiode(
                            netto = 1000,
                            fom = måned.fraOgMed,
                            tom = måned.tilOgMed,
                            grunnbelop = 130160,
                        ),
                    ),
                )
            },
            feilendeFnr = emptyList(),
        )
        return lagService(
            fradragssjekkRunPostgresRepo = repo,
            fradragssjekkOppgaveoppretter = oppgaveoppretter,
            sakService = mock {
                on { hentSakIdSaksnummerOgFnrForAlleSakerNyesteFørst() } doReturn saker
                saker.forEach { sak ->
                    on { hentGjeldendeVedtaksdata(sak.sakId, måned) } doReturn gjeldendeVedtaksdataPerSak.getValue(sak.sakId).right()
                }
            },
            utbetalingsRepo = mock {
                on { hentOversendteUtbetalingerForSakIder(sakIder) } doReturn saker.associate { sak ->
                    sak.sakId to utbetalingerNy(
                        clock = fixedClock,
                        sakId = sak.sakId,
                        periode = måned,
                        beløp = gjeldendeMånedsutbetaling,
                    )
                }
            },
            pesysKlient = mock {
                on { hentVedtakForPersonPaaDatoAlder(saker.map { it.fnr }, måned.fraOgMed) } doReturn pesysSvar.right()
            },
        )
    }

    private fun lagService(
        fradragssjekkRunPostgresRepo: FradragssjekkRunPostgresRepo = mock(),
        utbetalingsRepo: økonomi.domain.utbetaling.UtbetalingRepo = defaultMock(),
        fradragssjekkOppgaveoppretter: FradragssjekkOppgaveoppretter = defaultMock(),
        sakService: SakService = defaultMock(),
        aapKlient: AapApiInternClient = defaultMock(),
        pesysKlient: PesysClient = defaultMock(),
    ): FradragsjobbenServiceImpl {
        return FradragsjobbenServiceImpl(
            aapKlient = aapKlient,
            pesysKlient = pesysKlient,
            sakService = sakService,
            fradragssjekkOppgaveoppretter = fradragssjekkOppgaveoppretter,
            utbetalingsRepo = utbetalingsRepo,
            satsFactory = defaultMock(),
            fradragssjekkRunPostgresRepo = fradragssjekkRunPostgresRepo,
            clock = fixedClock,
        )
    }
}
