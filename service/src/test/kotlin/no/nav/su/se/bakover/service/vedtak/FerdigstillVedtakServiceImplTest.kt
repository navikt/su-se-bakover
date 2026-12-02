package no.nav.su.se.bakover.service.vedtak

import arrow.core.left
import arrow.core.right
import behandling.domain.BehandlingMedOppgave
import dokument.domain.Brevtype
import dokument.domain.Dokument
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.brev.BrevService
import dokument.domain.distribuering.Distribueringsadresse
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.beInstanceOf
import io.kotest.matchers.types.beOfType
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.desember
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.domain.brev.command.IverksettRevurderingDokumentCommand
import no.nav.su.se.bakover.domain.brev.command.IverksettSøknadsbehandlingDokumentCommand
import no.nav.su.se.bakover.domain.fritekst.Fritekst
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.fritekst.FritekstType
import no.nav.su.se.bakover.domain.mottaker.MottakerFnrDomain
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.mottaker.ReferanseTypeMottaker
import no.nav.su.se.bakover.domain.oppgave.OppdaterOppgaveInfo
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.revurdering.årsak.Revurderingsårsak
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtak
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtakMedUtbetaling
import no.nav.su.se.bakover.oppgave.domain.KunneIkkeLukkeOppgave
import no.nav.su.se.bakover.oppgave.domain.KunneIkkeOppdatereOppgave
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.TikkendeKlokke
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.attestant
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.ikkeSendBrev
import no.nav.su.se.bakover.test.oppgave.nyOppgaveHttpKallResponse
import no.nav.su.se.bakover.test.satsFactoryTestPåDato
import no.nav.su.se.bakover.test.shouldBeType
import no.nav.su.se.bakover.test.søknadsbehandlingIverksattInnvilget
import no.nav.su.se.bakover.test.utbetaling.oversendtUtbetalingMedKvittering
import no.nav.su.se.bakover.test.vedtakIverksattGjenopptakAvYtelseFraIverksattStans
import no.nav.su.se.bakover.test.vedtakIverksattStansAvYtelseFraIverksattSøknadsbehandlingsvedtak
import no.nav.su.se.bakover.test.vedtakRevurderingIverksattInnvilget
import no.nav.su.se.bakover.test.vedtakSøknadsbehandlingIverksattInnvilget
import no.nav.su.se.bakover.vedtak.application.FerdigstillVedtakServiceImpl
import no.nav.su.se.bakover.vedtak.application.VedtakService
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.utbetaling.Utbetaling
import økonomi.domain.utbetaling.UtbetalingRepo
import java.time.Clock
import java.time.LocalDate

internal class FerdigstillVedtakServiceImplTest {

    @Test
    fun `prøver ikke ferdigstille dersom kvittering er feil`() {
        FerdigstillVedtakServiceMocks {
            service.ferdigstillVedtakEtterUtbetaling(
                oversendtUtbetalingMedKvittering(
                    utbetalingsstatus = Kvittering.Utbetalingsstatus.FEIL,
                ),
            ) shouldBe Unit.right()
            verifyNoInteractions(vedtakService)
        }
    }

    @Test
    fun `prøver ikke å ferdigstille dersom utbetalingstype er gjennoppta`() {
        FerdigstillVedtakServiceMocks {
            service.ferdigstillVedtakEtterUtbetaling(
                vedtakIverksattGjenopptakAvYtelseFraIverksattStans(
                    periode = februar(2021).rangeTo(desember(2021)),
                ).let { (sak, vedtak) ->
                    val utbetaling =
                        sak.utbetalinger.single { it.id == vedtak.utbetalingId } as Utbetaling.OversendtUtbetaling.MedKvittering
                    require(utbetaling.erReaktivering())
                    utbetaling
                },
            ) shouldBe Unit.right()
            verifyNoInteractions(vedtakService)
        }
    }

    @Test
    fun `prøver ikke å ferdigstille dersom utbetalingstype er stans`() {
        FerdigstillVedtakServiceMocks {
            service.ferdigstillVedtakEtterUtbetaling(
                vedtakIverksattStansAvYtelseFraIverksattSøknadsbehandlingsvedtak().let { (sak, vedtak) ->
                    val utbetaling =
                        sak.utbetalinger.single { it.id == vedtak.utbetalingId } as Utbetaling.OversendtUtbetaling.MedKvittering
                    require(utbetaling.erStans())
                    utbetaling
                },
            ) shouldBe Unit.right()
            verifyNoInteractions(vedtakService)
        }
    }

    @Test
    fun `ferdigstill NY ender i feil hvis utbetalinga ikke kan kobles til et vedtak`() {
        val (sak, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget()

        FerdigstillVedtakServiceMocks(
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn null
            },
        ) {
            val utbetaling =
                (sak.utbetalinger.first() as Utbetaling.OversendtUtbetaling.MedKvittering)
            val feil =
                service.ferdigstillVedtakEtterUtbetaling(utbetaling)
            feil shouldBe KunneIkkeFerdigstilleVedtakMedUtbetaling.FantIkkeVedtakForUtbetalingId(vedtak.utbetalingId)
                .left()

            verify(vedtakService).hentForUtbetaling(vedtak.utbetalingId)
        }
    }

    @Test
    fun `ferdigstill NY kaster feil hvis man ikke finner person for generering av brev`() {
        val (sak, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget()

        FerdigstillVedtakServiceMocks(
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn vedtak
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn KunneIkkeLageDokument.FeilVedHentingAvInformasjon.left()
            },
            fritekstService = mock {
                on { hentFritekst(any(), any(), anyOrNull()) } doReturn Fritekst(
                    referanseId = vedtak.behandling.id.value,
                    type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                    fritekst = "fritekst",
                ).right()
            },
        ) {
            val utbetaling = sak.utbetalinger.first() as Utbetaling.OversendtUtbetaling.MedKvittering
            val feil =
                service.ferdigstillVedtakEtterUtbetaling(utbetaling)
            feil shouldBe KunneIkkeFerdigstilleVedtak.KunneIkkeGenerereBrev(
                KunneIkkeLageDokument.FeilVedHentingAvInformasjon,
            ).left()

            verify(vedtakService).hentForUtbetaling(vedtak.utbetalingId, null)
            verify(brevService).lagDokumentPdf(eq(vedtak.behandling.lagBrevCommand(satsFactoryTestPåDato(), fritekst = "fritekst")), anyOrNull())
        }
    }

    @Test
    fun `ferdigstillelse etter utbetaling kaster feil hvis generering av brev feiler`() {
        val (sak, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget()

        val underliggendeFeil = KunneIkkeLageDokument.FeilVedGenereringAvPdf
        FerdigstillVedtakServiceMocks(
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn vedtak
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn underliggendeFeil.left()
            },
            fritekstService = mock {
                on { hentFritekst(any(), any(), anyOrNull()) } doReturn Fritekst(
                    referanseId = vedtak.behandling.id.value,
                    type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                    fritekst = "fritekst",
                ).right()
            },
        ) {
            val utbetaling =
                (sak.utbetalinger.first() as Utbetaling.OversendtUtbetaling.MedKvittering)
            val feil =
                service.ferdigstillVedtakEtterUtbetaling(utbetaling)
            feil shouldBe KunneIkkeFerdigstilleVedtak.KunneIkkeGenerereBrev(
                underliggendeFeil,
            ).left()

            inOrder(
                *all(),
            ) {
                verify(vedtakService).hentForUtbetaling(argThat { it shouldBe vedtak.utbetalingId }, eq(null))
                verify(brevService).lagDokumentPdf(
                    argThat { it shouldBe beOfType<IverksettSøknadsbehandlingDokumentCommand.Innvilgelse>() },
                    anyOrNull(),
                )
            }
        }
    }

    @Test
    fun `ferdigstill NY etter utbetaling går fint`() {
        val (sak, vedtak) = vedtakSøknadsbehandlingIverksattInnvilget()

        val pdf = PdfA("brev".toByteArray())
        FerdigstillVedtakServiceMocks(
            oppgaveService = mock {
                on { lukkOppgaveMedSystembruker(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn vedtak
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn Dokument.UtenMetadata.Vedtak(
                    opprettet = fixedTidspunkt,
                    tittel = "tittel1",
                    generertDokument = pdf,
                    generertDokumentJson = "brev",
                ).right()
            },
            fritekstService = mock {
                on { hentFritekst(any(), any(), anyOrNull()) } doReturn Fritekst(
                    referanseId = vedtak.behandling.id.value,
                    type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                    fritekst = "fritekst",
                ).right()
            },
            mottakerService = mock {
                on { hentMottaker(any(), any(), anyOrNull()) } doReturn null.right()
            },
        ) {
            val utbetaling =
                sak.utbetalinger.first() as Utbetaling.OversendtUtbetaling.MedKvittering
            service.ferdigstillVedtakEtterUtbetaling(utbetaling, TestSessionFactory.transactionContext)

            verify(vedtakService).hentForUtbetaling(
                argThat { it shouldBe vedtak.utbetalingId },
                eq(TestSessionFactory.transactionContext),
            )
            verify(brevService).lagDokumentPdf(
                argThat { it shouldBe beOfType<IverksettSøknadsbehandlingDokumentCommand.Innvilgelse>() },
                anyOrNull(),
            )
            verify(brevService).lagreDokument(
                argThat {
                    it.generertDokument shouldBe pdf
                    it.metadata shouldBe Dokument.Metadata(sakId = sak.id, vedtakId = vedtak.id)
                },
                argThat { it shouldBe TestSessionFactory.transactionContext },
            )
            verify(oppgaveService).lukkOppgaveMedSystembruker(
                argThat { it shouldBe (vedtak.behandling as BehandlingMedOppgave).oppgaveId },
                argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(vedtak.attestant.navIdent) },
            )
            org.mockito.kotlin.verifyNoMoreInteractions(*all())
        }
    }

    @Test
    fun `ferdigstill NY etter utbetaling lager kopi for IverksattRevurdering`() {
        val (sak, vedtak) = vedtakRevurderingIverksattInnvilget()

        val pdf = PdfA("brev".toByteArray())
        val ekstraMottaker = MottakerFnrDomain(
            foedselsnummer = Fnr.generer(),
            navn = "Ekstra Mottaker",
            adresse = Distribueringsadresse(
                adresselinje1 = "Gate 2",
                postnummer = "0002",
                poststed = "Oslo",
                adresselinje2 = null,
                adresselinje3 = null,
            ),
            sakId = sak.id,
            referanseId = vedtak.behandling.id.value,
            referanseType = ReferanseTypeMottaker.REVURDERING,
            brevtype = Brevtype.VEDTAK,
        )

        FerdigstillVedtakServiceMocks(
            oppgaveService = mock {
                on { lukkOppgaveMedSystembruker(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn vedtak
            },
            brevService = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn Dokument.UtenMetadata.Vedtak(
                    opprettet = fixedTidspunkt,
                    tittel = "tittel1",
                    generertDokument = pdf,
                    generertDokumentJson = "brev",
                ).right()
            },
            fritekstService = mock {
                on { hentFritekst(any(), any(), anyOrNull()) } doReturn Fritekst(
                    referanseId = vedtak.behandling.id.value,
                    type = FritekstType.VEDTAKSBREV_REVURDERING,
                    fritekst = "fritekst",
                ).right()
            },
            mottakerService = mock {
                on {
                    hentMottaker(
                        any(),
                        any(),
                        anyOrNull(),
                    )
                } doReturn ekstraMottaker.right()
            },
        ) {
            val utbetaling = sak.utbetalinger.first { it.id == vedtak.utbetalingId } as Utbetaling.OversendtUtbetaling.MedKvittering

            service.ferdigstillVedtakEtterUtbetaling(utbetaling, TestSessionFactory.transactionContext)

            verify(vedtakService).hentForUtbetaling(
                argThat { it shouldBe vedtak.utbetalingId },
                eq(TestSessionFactory.transactionContext),
            )

            verify(brevService).lagDokumentPdf(
                argThat { it should beInstanceOf<IverksettRevurderingDokumentCommand>() },
                anyOrNull(),
            )

            verify(brevService, times(2)).lagreDokument(
                argThat {
                    it.generertDokument shouldBe pdf
                    it.metadata.sakId shouldBe sak.id
                },
                eq(TestSessionFactory.transactionContext),
            )

            verify(oppgaveService).lukkOppgaveMedSystembruker(
                argThat { it shouldBe (vedtak.behandling as BehandlingMedOppgave).oppgaveId },
                argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(vedtak.attestant.navIdent) },
            )

            verify(mottakerService).hentMottaker(
                argThat {
                    it.referanseType shouldBe ReferanseTypeMottaker.REVURDERING
                    it.referanseId shouldBe vedtak.behandling.id.value
                    it.brevtype shouldBe Brevtype.VEDTAK
                },
                argThat { it shouldBe sak.id },
                eq(TestSessionFactory.transactionContext),
            )

            org.mockito.kotlin.verifyNoMoreInteractions(
                oppgaveService,
                vedtakService,
                brevService,
                mottakerService,
            )
        }
    }

    @Test
    fun `ferdigstill NY av regulering av grunnbeløp etter utbetaling skal ikke sende brev men skal lukke oppgave`() {
        val clock = TikkendeKlokke()
        val (sak, vedtak) = vedtakRevurderingIverksattInnvilget(
            sakOgVedtakSomKanRevurderes = vedtakSøknadsbehandlingIverksattInnvilget(
                clock = clock,
            ),
            revurderingsårsak = Revurderingsårsak(
                årsak = Revurderingsårsak.Årsak.REGULER_GRUNNBELØP,
                Revurderingsårsak.Begrunnelse.create("Regulering av grunnbeløpet påvirket ytelsen."),
            ),
            brevvalg = ikkeSendBrev(),
            clock = clock,
        )

        FerdigstillVedtakServiceMocks(
            oppgaveService = mock {
                on { lukkOppgaveMedSystembruker(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            vedtakService = mock {
                on { hentForUtbetaling(any(), anyOrNull()) } doReturn vedtak
            },
            clock = clock,
        ) {
            service.ferdigstillVedtakEtterUtbetaling(
                sak.utbetalinger.single { it.id == vedtak.utbetalingId }
                    .shouldBeType<Utbetaling.OversendtUtbetaling.MedKvittering>(),
            )

            inOrder(
                *all(),
            ) {
                verify(vedtakService).hentForUtbetaling(vedtak.utbetalingId)
                verify(oppgaveService).lukkOppgaveMedSystembruker(
                    argThat { (vedtak.behandling as BehandlingMedOppgave).oppgaveId },
                    argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(vedtak.attestant.navIdent) },
                )
            }
        }
    }

    @Test
    fun `svarer med feil dersom lukking av oppgave feiler`() {
        val behandling = søknadsbehandlingIverksattInnvilget().second

        FerdigstillVedtakServiceMocks(
            oppgaveService = mock {
                on { lukkOppgaveMedSystembruker(any(), any()) } doAnswer {
                    KunneIkkeLukkeOppgave.FeilVedHentingAvOppgave(it.getArgument(0)).left()
                }
            },
        ) {
            service.lukkOppgaveMedSystembruker(
                behandling = behandling,
                tilordnetRessurs = OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent),
            ) shouldBe KunneIkkeLukkeOppgave.FeilVedHentingAvOppgave(behandling.oppgaveId)
                .left()

            inOrder(
                *all(),
            ) {
                verify(oppgaveService).lukkOppgaveMedSystembruker(
                    argThat { it shouldBe behandling.oppgaveId },
                    argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
                )
            }
        }
    }

    @Test
    fun `lukk oppgave med systembruker svarer med null dersom oppgaven allerede er ferdigstilt`() {
        val behandling = søknadsbehandlingIverksattInnvilget().second

        FerdigstillVedtakServiceMocks(
            oppgaveService = mock {
                on { lukkOppgaveMedSystembruker(any(), any()) } doAnswer {
                    KunneIkkeLukkeOppgave.FeilVedOppdateringAvOppgave(
                        oppgaveId = it.getArgument(0),
                        originalFeil = KunneIkkeOppdatereOppgave.OppgaveErFerdigstilt(
                            ferdigstiltTidspunkt = fixedTidspunkt,
                            ferdigstiltAv = behandling.saksbehandler,
                            jsonRequest = null,
                            jsonResponse = "{}",
                        ),
                    ).left()
                }
            },
        ) {
            service.lukkOppgaveMedSystembruker(
                behandling = behandling,
                tilordnetRessurs = OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent),
            ) shouldBe null.right()

            verify(oppgaveService).lukkOppgaveMedSystembruker(
                argThat { it shouldBe behandling.oppgaveId },
                argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
            )
            org.mockito.kotlin.verifyNoMoreInteractions(oppgaveService)
        }
    }

    internal data class FerdigstillVedtakServiceMocks(
        val oppgaveService: OppgaveService = mock(),
        val clock: Clock = fixedClock,
        val brevService: BrevService = mock(),
        val vedtakService: VedtakService = mock(),
        val utbetalingRepo: UtbetalingRepo = mock(),
        val fritekstService: FritekstService = mock(),
        val mottakerService: MottakerService = mock(),
        val runTest: FerdigstillVedtakServiceMocks.() -> Unit,
    ) {
        val service = FerdigstillVedtakServiceImpl(
            brevService = brevService,
            oppgaveService = oppgaveService,
            vedtakService = vedtakService,
            clock = clock,
            satsFactory = satsFactoryTestPåDato(LocalDate.now(clock)),
            fritekstService = fritekstService,
            mottakerService = mottakerService,
        )

        init {
            runTest()
            verifyNoMoreInteractions()
        }

        fun all() = listOf(
            oppgaveService,
            brevService,
            vedtakService,
            utbetalingRepo,
        ).toTypedArray()

        private fun verifyNoMoreInteractions() {
            org.mockito.kotlin.verifyNoMoreInteractions(
                *all(),
            )
        }
    }
}
