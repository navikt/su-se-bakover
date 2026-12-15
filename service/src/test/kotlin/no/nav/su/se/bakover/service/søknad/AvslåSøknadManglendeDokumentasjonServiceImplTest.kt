package no.nav.su.se.bakover.service.søknad

import arrow.core.left
import arrow.core.nonEmptyListOf
import arrow.core.right
import behandling.søknadsbehandling.domain.GrunnlagsdataOgVilkårsvurderingerSøknadsbehandling
import dokument.domain.Dokument
import dokument.domain.Dokumenttilstand
import dokument.domain.brev.BrevService
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.Stønadsperiode
import no.nav.su.se.bakover.common.domain.attestering.Attestering
import no.nav.su.se.bakover.common.domain.attestering.Attesteringshistorikk
import no.nav.su.se.bakover.common.domain.tid.endOfMonth
import no.nav.su.se.bakover.common.domain.tid.startOfMonth
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.revurdering.brev.BrevvalgBehandling
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.sak.oppdaterSøknadsbehandling
import no.nav.su.se.bakover.domain.statistikk.Kode6Vurdering
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.SøknadInnhold
import no.nav.su.se.bakover.domain.søknadsbehandling.IverksattSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingsHandling
import no.nav.su.se.bakover.domain.søknadsbehandling.Søknadsbehandlingshistorikk
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksattAvslåttSøknadsbehandlingResponse
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksattSøknadsbehandlingResponse
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksettSøknadsbehandlingService
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.AvslagSøknadCmd
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.KunneIkkeAvslåSøknad
import no.nav.su.se.bakover.domain.søknadsbehandling.stønadsperiode.Aldersvurdering
import no.nav.su.se.bakover.domain.vedtak.VedtakAvslagVilkår
import no.nav.su.se.bakover.oppgave.domain.KunneIkkeLukkeOppgave
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.bosituasjonEpsUnder67
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.formuegrenserFactoryTestPåDato
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.test.nySøknadsbehandlingUtenStønadsperiode
import no.nav.su.se.bakover.test.nySøknadsbehandlingshendelse
import no.nav.su.se.bakover.test.oppgave.nyOppgaveHttpKallResponse
import no.nav.su.se.bakover.test.oppgave.oppgaveId
import no.nav.su.se.bakover.test.person
import no.nav.su.se.bakover.test.personMedAdresse
import no.nav.su.se.bakover.test.saksbehandler
import no.nav.su.se.bakover.test.satsFactoryTestPåDato
import no.nav.su.se.bakover.test.simulering.simulerUtbetaling
import no.nav.su.se.bakover.test.søknad.nySakMedjournalførtSøknadOgOppgave
import no.nav.su.se.bakover.test.søknad.søknadId
import no.nav.su.se.bakover.test.søknadsbehandlingIverksattInnvilget
import no.nav.su.se.bakover.test.søknadsbehandlingVilkårsvurdertInnvilget
import no.nav.su.se.bakover.test.vilkår.formuevilkårMedEps0Innvilget
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import person.domain.PersonService
import satser.domain.SatsFactory
import vilkår.common.domain.Avslagsgrunn
import vilkår.formue.domain.FormuegrenserFactory
import vilkår.opplysningsplikt.domain.OpplysningspliktBeskrivelse
import vilkår.opplysningsplikt.domain.OpplysningspliktVilkår
import vilkår.opplysningsplikt.domain.Opplysningspliktgrunnlag
import vilkår.opplysningsplikt.domain.VurderingsperiodeOpplysningsplikt
import økonomi.application.utbetaling.UtbetalingService
import økonomi.domain.utbetaling.Utbetaling
import java.time.Clock
import java.time.LocalDate

internal class AvslåSøknadManglendeDokumentasjonServiceImplTest {

    @Test
    fun `kan avslå en søknad uten påbegynt behandling`() {
        // Vi får testet alt minus sideeffektene (som skjer i IverksettSøknadsbehandlingService og testes isolert sett der.)
        val (sak, uavklart) = nySøknadsbehandlingUtenStønadsperiode(sakOgSøknad = nySakMedjournalførtSøknadOgOppgave())

        val mockedDokument = Dokument.UtenMetadata.Vedtak(
            opprettet = fixedTidspunkt,
            tittel = "testTittel",
            generertDokument = PdfA("testData".toByteArray()),
        )
        val mockedBrevvalg = BrevvalgBehandling.Valgt.SendBrev.opprett(
            bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
        )
        AvslåSøknadServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknad(any()) } doReturn sak.right()
            },
            utbetalingService = mock {
                doAnswer { invocation ->
                    simulerUtbetaling(
                        utbetalingerPåSak = sak.utbetalinger,
                        invocation.getArgument(0) as Utbetaling.UtbetalingForSimulering,
                        fixedClock,
                    )
                }.whenever(it).simulerUtbetaling(any())
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn mockedDokument.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
        ).let { serviceAndMocks ->
            val actualSak = serviceAndMocks.service.avslå(
                AvslagSøknadCmd(
                    uavklart.søknad.id,
                    saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                    fritekst = "fritekst",
                    brevvalgSøknadsbehandling = mockedBrevvalg,
                ),
            ).getOrFail()

            val expectedPeriode = Periode.create(
                fraOgMed = LocalDate.now(serviceAndMocks.clock).startOfMonth(),
                tilOgMed = LocalDate.now(serviceAndMocks.clock).endOfMonth(),
            )

            val expectedSaksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo")
            val expectedSøknadsbehandling = IverksattSøknadsbehandling.Avslag.UtenBeregning(
                id = uavklart.id,
                opprettet = uavklart.opprettet,
                sakId = uavklart.sakId,
                saksnummer = uavklart.saksnummer,
                søknad = uavklart.søknad,
                oppgaveId = uavklart.oppgaveId,
                fnr = uavklart.fnr,
                saksbehandler = expectedSaksbehandler,
                attesteringer = Attesteringshistorikk.create(
                    listOf(
                        Attestering.Iverksatt(
                            attestant = NavIdentBruker.Attestant("saksbehandlerSomAvslo"),
                            opprettet = fixedTidspunkt,
                        ),
                    ),
                ),
                aldersvurdering = Aldersvurdering.SkalIkkeVurderes(Stønadsperiode.create(expectedPeriode)),
                grunnlagsdataOgVilkårsvurderinger = GrunnlagsdataOgVilkårsvurderingerSøknadsbehandling(
                    grunnlagsdata = uavklart.grunnlagsdata,
                    vilkårsvurderinger = uavklart.vilkårsvurderinger.oppdaterVilkår(
                        OpplysningspliktVilkår.Vurdert.tryCreate(
                            vurderingsperioder = nonEmptyListOf(
                                VurderingsperiodeOpplysningsplikt.create(
                                    id = (actualSak.søknadsbehandlinger[0].vilkårsvurderinger.opplysningsplikt as OpplysningspliktVilkår.Vurdert).vurderingsperioder[0].id,
                                    opprettet = Tidspunkt.now(fixedClock),
                                    grunnlag = Opplysningspliktgrunnlag(
                                        id = (actualSak.søknadsbehandlinger[0].vilkårsvurderinger.opplysningsplikt).grunnlag[0].id,
                                        opprettet = Tidspunkt.now(fixedClock),
                                        periode = expectedPeriode,
                                        beskrivelse = OpplysningspliktBeskrivelse.UtilstrekkeligDokumentasjon,
                                    ),
                                    periode = expectedPeriode,
                                ),
                            ),
                        ).getOrFail(),
                    ),
                    eksterneGrunnlag = uavklart.eksterneGrunnlag,
                ),
                sakstype = sak.type,
                søknadsbehandlingsHistorikk = Søknadsbehandlingshistorikk.createFromExisting(
                    listOf(
                        nySøknadsbehandlingshendelse(
                            saksbehandler = saksbehandler,
                            handling = SøknadsbehandlingsHandling.StartetBehandling,
                        ),
                        nySøknadsbehandlingshendelse(
                            saksbehandler = expectedSaksbehandler,
                            handling = SøknadsbehandlingsHandling.OppdatertOpplysningsplikt,
                        ),
                    ),
                ),
                omgjøringsårsak = null,
                omgjøringsgrunn = null,
                brevvalgSøknadsbehandling = mockedBrevvalg,
            )

            val expectedVedtak = VedtakAvslagVilkår.createFromPersistence(
                id = actualSak.vedtakListe[0].id,
                opprettet = fixedTidspunkt,
                behandling = expectedSøknadsbehandling,
                saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                attestant = NavIdentBruker.Attestant("saksbehandlerSomAvslo"),
                periode = expectedSøknadsbehandling.periode,
                avslagsgrunner = listOf(Avslagsgrunn.MANGLENDE_DOKUMENTASJON),
                dokumenttilstand = Dokumenttilstand.IKKE_GENERERT_ENDA,
            )

            val expectedSak = sak.oppdaterSøknadsbehandling(expectedSøknadsbehandling)
                .copy(
                    vedtakListe = listOf(expectedVedtak),
                )

            actualSak shouldBe expectedSak

            verify(serviceAndMocks.sakService).hentSakForSøknad(argThat { it shouldBe uavklart.søknad.id })

            verify(serviceAndMocks.iverksettSøknadsbehandlingService).iverksett(
                argThat<IverksattSøknadsbehandlingResponse<IverksattSøknadsbehandling.Avslag.UtenBeregning>> {
                    it shouldBe IverksattAvslåttSøknadsbehandlingResponse(
                        sak = expectedSak,
                        vedtak = expectedVedtak,
                        dokument = Dokument.MedMetadata.Vedtak(
                            utenMetadata = mockedDokument,
                            metadata = Dokument.Metadata(
                                sakId = sak.id,
                                søknadId = null,
                                vedtakId = expectedVedtak.id,
                                revurderingId = null,
                                klageId = null,
                                journalpostId = null,
                                brevbestillingId = null,
                            ),
                            distribueringsadresse = null,
                        ),
                        oppgaveSomSkalLukkes = expectedSøknadsbehandling.oppgaveId,
                        clock = fixedClock,
                    )
                },
                eq(ordinærKode6Vurdering),
            )
            serviceAndMocks.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `kan avslå en søknad med påbegynt behandling`() {
        val (sak, vilkårsvurdertInnvilget) = søknadsbehandlingVilkårsvurdertInnvilget()

        val mockedDokument = Dokument.UtenMetadata.Vedtak(
            opprettet = fixedTidspunkt,
            tittel = "testTittel",
            generertDokument = PdfA("testData".toByteArray()),
        )

        AvslåSøknadServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknad(any()) } doReturn sak.right()
            },
            utbetalingService = mock {
                doAnswer { invocation ->
                    simulerUtbetaling(
                        utbetalingerPåSak = sak.utbetalinger,
                        invocation.getArgument(0) as Utbetaling.UtbetalingForSimulering,
                        fixedClock,
                    )
                }.whenever(it).simulerUtbetaling(any())
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn mockedDokument.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn KunneIkkeLukkeOppgave.FeilVedHentingAvOppgave(oppgaveId).left()
            },
        ).let { serviceAndMocks ->

            val actualSak = serviceAndMocks.service.avslå(
                AvslagSøknadCmd(
                    søknadId,
                    saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                    fritekst = "fritekst",
                    brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                        bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                    ),
                ),
            ).getOrFail()

            val expectedPeriode = vilkårsvurdertInnvilget.periode
            val expectedSaksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo")
            val expectedSøknadsbehandling = IverksattSøknadsbehandling.Avslag.UtenBeregning(
                id = vilkårsvurdertInnvilget.id,
                opprettet = vilkårsvurdertInnvilget.opprettet,
                sakId = vilkårsvurdertInnvilget.sakId,
                saksnummer = vilkårsvurdertInnvilget.saksnummer,
                søknad = vilkårsvurdertInnvilget.søknad,
                oppgaveId = vilkårsvurdertInnvilget.oppgaveId,
                fnr = vilkårsvurdertInnvilget.fnr,
                saksbehandler = expectedSaksbehandler,
                attesteringer = Attesteringshistorikk.create(
                    listOf(
                        Attestering.Iverksatt(
                            attestant = NavIdentBruker.Attestant("saksbehandlerSomAvslo"),
                            opprettet = fixedTidspunkt,
                        ),
                    ),
                ),
                aldersvurdering = vilkårsvurdertInnvilget.aldersvurdering,
                grunnlagsdataOgVilkårsvurderinger = vilkårsvurdertInnvilget.grunnlagsdataOgVilkårsvurderinger.oppdaterVilkårsvurderinger(
                    vilkårsvurdertInnvilget.vilkårsvurderinger.oppdaterVilkår(
                        OpplysningspliktVilkår.Vurdert.tryCreate(
                            vurderingsperioder = nonEmptyListOf(
                                VurderingsperiodeOpplysningsplikt.create(
                                    id = (actualSak.søknadsbehandlinger[0].vilkårsvurderinger.opplysningsplikt as OpplysningspliktVilkår.Vurdert).vurderingsperioder[0].id,
                                    opprettet = Tidspunkt.now(fixedClock),
                                    grunnlag = Opplysningspliktgrunnlag(
                                        id = (actualSak.søknadsbehandlinger[0].vilkårsvurderinger.opplysningsplikt).grunnlag[0].id,
                                        opprettet = Tidspunkt.now(fixedClock),
                                        periode = expectedPeriode,
                                        beskrivelse = OpplysningspliktBeskrivelse.UtilstrekkeligDokumentasjon,
                                    ),
                                    periode = expectedPeriode,
                                ),
                            ),
                        ).getOrFail(),
                    ),
                ),
                sakstype = sak.type,
                søknadsbehandlingsHistorikk = vilkårsvurdertInnvilget.søknadsbehandlingsHistorikk.leggTilNyeHendelser(
                    nonEmptyListOf(
                        nySøknadsbehandlingshendelse(
                            saksbehandler = expectedSaksbehandler,
                            handling = SøknadsbehandlingsHandling.OppdatertOpplysningsplikt,
                        ),
                    ),
                ),
                omgjøringsårsak = null,
                omgjøringsgrunn = null,
                brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                    bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,

                ),
            )

            val expectedVedtak = VedtakAvslagVilkår.createFromPersistence(
                id = actualSak.vedtakListe[0].id,
                opprettet = fixedTidspunkt,
                behandling = expectedSøknadsbehandling,
                saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                attestant = NavIdentBruker.Attestant("saksbehandlerSomAvslo"),
                periode = expectedSøknadsbehandling.periode,
                avslagsgrunner = listOf(Avslagsgrunn.MANGLENDE_DOKUMENTASJON),
                dokumenttilstand = Dokumenttilstand.IKKE_GENERERT_ENDA,
            )

            val expectedSak = sak.oppdaterSøknadsbehandling(expectedSøknadsbehandling)
                .copy(
                    vedtakListe = listOf(expectedVedtak),
                )

            verify(serviceAndMocks.sakService).hentSakForSøknad(argThat { it shouldBe vilkårsvurdertInnvilget.søknad.id })

            verify(serviceAndMocks.iverksettSøknadsbehandlingService).iverksett(
                argThat<IverksattSøknadsbehandlingResponse<IverksattSøknadsbehandling.Avslag.UtenBeregning>> {
                    it shouldBe IverksattAvslåttSøknadsbehandlingResponse(
                        sak = expectedSak,
                        vedtak = expectedVedtak,
                        dokument = Dokument.MedMetadata.Vedtak(
                            utenMetadata = mockedDokument,
                            metadata = Dokument.Metadata(
                                sakId = sak.id,
                                søknadId = null,
                                vedtakId = expectedVedtak.id,
                                revurderingId = null,
                                klageId = null,
                                journalpostId = null,
                                brevbestillingId = null,
                            ),
                            distribueringsadresse = null,
                        ),
                        oppgaveSomSkalLukkes = expectedSøknadsbehandling.oppgaveId,
                        clock = fixedClock,
                    )
                },
                eq(ordinærKode6Vurdering),
            )
            serviceAndMocks.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `svarer med feil dersom ugyldig tilstand`() {
        val (sak, _) = søknadsbehandlingIverksattInnvilget()

        val serviceAndMocks = AvslåSøknadServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknad(any()) } doReturn sak.right()
            },
        )
        assertThrows<IllegalStateException> {
            serviceAndMocks.service.avslå(
                AvslagSøknadCmd(
                    søknadId,
                    saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                    fritekst = "fritekst",
                    brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                        bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                    ),
                ),
            )
        }.message shouldContain "Ingen åpen søknadsbehandling for søknad="
        verify(serviceAndMocks.sakService).hentSakForSøknad(søknadId)
        serviceAndMocks.verifyNoMoreInteractions()
    }

    @Test
    fun `avslag ved manglende dokumentasjon inkluderer eps fra behandlingens bosituasjon i kode 6 vurderingen`() {
        val eps = Fnr.generer()
        val bosituasjon = bosituasjonEpsUnder67(fnr = eps)
        val (sak, behandling) = søknadsbehandlingVilkårsvurdertInnvilget(
            customGrunnlag = listOf(bosituasjon),
            customVilkår = listOf(formuevilkårMedEps0Innvilget(bosituasjon = nonEmptyListOf(bosituasjon))),
        )
        val kode6VurderingMedEps = Kode6Vurdering(true)

        AvslåSøknadServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknad(any()) } doReturn sak.right()
            },
            utbetalingService = mock {
                doAnswer { invocation ->
                    simulerUtbetaling(
                        utbetalingerPåSak = sak.utbetalinger,
                        invocation.getArgument(0) as Utbetaling.UtbetalingForSimulering,
                        fixedClock,
                    )
                }.whenever(it).simulerUtbetaling(any())
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn Dokument.UtenMetadata.Vedtak(
                    opprettet = fixedTidspunkt,
                    tittel = "testTittel",
                    generertDokument = PdfA("testData".toByteArray()),
                ).right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            sakStatistikkService = mock {
                on { vurderKode6ForSøknad(any<SøknadInnhold>(), any()) } doReturn kode6VurderingMedEps
            },
        ).let { serviceAndMocks ->
            serviceAndMocks.service.avslå(
                AvslagSøknadCmd(
                    behandling.søknad.id,
                    saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                    fritekst = "fritekst",
                    brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                        bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                    ),
                ),
            ).getOrFail()

            verify(serviceAndMocks.sakStatistikkService).vurderKode6ForSøknad(
                eq(behandling.søknad.søknadInnhold),
                eq(listOf(eps)),
            )
            verify(serviceAndMocks.iverksettSøknadsbehandlingService).iverksett(
                any<IverksattSøknadsbehandlingResponse<IverksattSøknadsbehandling.Avslag.UtenBeregning>>(),
                eq(kode6VurderingMedEps),
            )
        }
    }

    @Test
    fun `skal feile dersom bruker mangler adresse i PDL`() {
        val (sak, uavklart) = nySøknadsbehandlingUtenStønadsperiode(sakOgSøknad = nySakMedjournalførtSøknadOgOppgave())

        val serviceAndMocks = AvslåSøknadServiceAndMocks(
            sakService = mock {
                on { hentSakForSøknad(any()) } doReturn sak.right()
            },
            personService = mock {
                on { hentPerson(any(), any()) } doReturn person().right()
            },
        )

        serviceAndMocks.service.avslå(
            AvslagSøknadCmd(
                uavklart.søknad.id,
                saksbehandler = NavIdentBruker.Saksbehandler("saksbehandlerSomAvslo"),
                fritekst = "fritekst",
                brevvalgSøknadsbehandling = BrevvalgBehandling.Valgt.SendBrev.opprett(
                    bestemtAv = BrevvalgBehandling.BestemtAv.Systembruker,
                ),
            ),
        ) shouldBe KunneIkkeAvslåSøknad.FantIkkeAdresseTilBruker("Fant ikke adresse til bruker i PDL").left()

        verify(serviceAndMocks.sakService).hentSakForSøknad(argThat { it shouldBe uavklart.søknad.id })
        verify(serviceAndMocks.personService).hentPerson(any(), any())
        serviceAndMocks.verifyNoMoreInteractions()
    }

    private companion object {
        val ordinærKode6Vurdering = Kode6Vurdering(false)
    }

    private data class AvslåSøknadServiceAndMocks(
        val clock: Clock = fixedClock,
        val iverksettSøknadsbehandlingService: IverksettSøknadsbehandlingService = mock(),
        val sakService: SakService = mock(),
        val satsFactory: SatsFactory = satsFactoryTestPåDato(),
        val formuegrenserFactory: FormuegrenserFactory = formuegrenserFactoryTestPåDato(),
        val utbetalingService: UtbetalingService = mock(),
        val brevService: BrevService = mock(),
        val oppgaveService: OppgaveService = mock(),
        val fritekstService: FritekstService = mock(),
        val personService: PersonService = mock {
            on { hentPerson(any(), any()) } doReturn personMedAdresse().right()
        },
        val sakStatistikkService: SakStatistikkService = mock {
            on { vurderKode6ForSøknad(any<SøknadInnhold>(), any()) } doReturn ordinærKode6Vurdering
        },
    ) {
        val service = AvslåSøknadManglendeDokumentasjonServiceImpl(
            clock = clock,
            sakService = sakService,
            satsFactory = satsFactory,
            formuegrenserFactory = formuegrenserFactory,
            iverksettSøknadsbehandlingService = iverksettSøknadsbehandlingService,
            utbetalingService = utbetalingService,
            brevService = brevService,
            oppgaveService = oppgaveService,
            personService = personService,
            sakStatistikkService = sakStatistikkService,
        )

        fun verifyNoMoreInteractions() {
            verifyNoMoreInteractions(
                sakService,
                iverksettSøknadsbehandlingService,
            )
        }
    }
}
