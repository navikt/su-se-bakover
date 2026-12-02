package no.nav.su.se.bakover.service.klage

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import behandling.klage.domain.Hjemmel
import behandling.klage.domain.KlageId
import behandling.klage.domain.Klagehjemler
import behandling.klage.domain.VurderingerTilKlage
import dokument.domain.Brevtype
import dokument.domain.Dokument
import dokument.domain.KunneIkkeLageDokument
import io.kotest.assertions.fail
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.attestering.Attestering
import no.nav.su.se.bakover.common.domain.attestering.Attesteringshistorikk
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.januar
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.brev.command.KlageDokumentCommand
import no.nav.su.se.bakover.domain.klage.Klage
import no.nav.su.se.bakover.domain.klage.Klageinstanshendelser
import no.nav.su.se.bakover.domain.klage.KunneIkkeLageBrevKommandoForKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeOversendeKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeOversendeTilKlageinstans
import no.nav.su.se.bakover.domain.klage.OversendtKlage
import no.nav.su.se.bakover.domain.mottaker.DistribueringsadresseRequest
import no.nav.su.se.bakover.domain.mottaker.LagreMottaker
import no.nav.su.se.bakover.domain.mottaker.MottakerIdentifikator
import no.nav.su.se.bakover.domain.mottaker.ReferanseTypeMottaker
import no.nav.su.se.bakover.domain.notat.ReferanseType
import no.nav.su.se.bakover.domain.oppgave.OppdaterOppgaveInfo
import no.nav.su.se.bakover.domain.sak.oppdaterKlage
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent
import no.nav.su.se.bakover.domain.statistikk.StatistikkEventObserver
import no.nav.su.se.bakover.test.TestSessionFactory
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.bekreftetAvvistVilkårsvurdertKlage
import no.nav.su.se.bakover.test.bekreftetVilkårsvurdertKlageTilVurdering
import no.nav.su.se.bakover.test.bekreftetVurdertKlage
import no.nav.su.se.bakover.test.dokumentUtenMetadataInformasjonAnnet
import no.nav.su.se.bakover.test.dokumentUtenMetadataVedtak
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.test.iverksattAvvistKlage
import no.nav.su.se.bakover.test.oppgave.nyOppgaveHttpKallResponse
import no.nav.su.se.bakover.test.opprettetKlage
import no.nav.su.se.bakover.test.oversendtKlage
import no.nav.su.se.bakover.test.person
import no.nav.su.se.bakover.test.påbegyntVilkårsvurdertKlage
import no.nav.su.se.bakover.test.påbegyntVurdertKlage
import no.nav.su.se.bakover.test.underkjentAvvistKlage
import no.nav.su.se.bakover.test.underkjentKlageTilVurdering
import no.nav.su.se.bakover.test.utfyltAvvistVilkårsvurdertKlage
import no.nav.su.se.bakover.test.utfyltVilkårsvurdertKlageTilVurdering
import no.nav.su.se.bakover.test.utfyltVurdertKlage
import no.nav.su.se.bakover.test.vurdertKlageTilAttestering
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import java.time.LocalDate
import java.util.UUID

internal class OversendKlageTest {

    @Test
    fun `fant ikke klage`() {
        val (sak, _) = oversendtKlage()
        val mocks = KlageServiceMocks(
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
        )
        val klageId = KlageId.generer()
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klageId,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.FantIkkeKlage.left()
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `en oversendtKlage er ikke en åpen klage`() {
        val klage = oversendtKlage().second
        klage.erÅpen() shouldBe false
    }

    @Test
    fun `Attestant og saksbehandler kan ikke være samme person`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
        )
        val attestant = NavIdentBruker.Attestant(klage.saksbehandler.navIdent)
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.AttestantOgSaksbehandlerKanIkkeVæreSammePerson.left()

        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `kunne ikke lage brevrequest`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn null
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            dokumentHendelseRepo = mock {
                on { hentVedtaksbrevdatoForSakOgVedtakId(any(), any(), anyOrNull()) } doReturn null
            },

        )
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.KunneIkkeLageBrevRequest(
            KunneIkkeLageBrevKommandoForKlage.FeilVedHentingAvVedtaksbrevDato,
        ).left()

        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(any())
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `fant ikke adresse til bruker i PDL`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val mocks = KlageServiceMocks(
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            personService = personServiceUtenAdresse(),
        )
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.FantIkkeAdresseTilBruker("Fant ikke adresse til bruker i PDL").left()

        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.personService).hentPerson(any(), any())
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Dokumentgenerering feilet`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },

            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn KunneIkkeLageDokument.FeilVedGenereringAvPdf.left()
            },
        )
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.KunneIkkeLageDokument(
            KunneIkkeLageDokument.FeilVedGenereringAvPdf,
        ).left()

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })

        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = Saksnummer(12345676),
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Fant ikke journalpost-id knyttet til vedtaket`() {
        val (sak, klage) = vurdertKlageTilAttestering()

        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },

            brevServiceMock = mock {
                on {
                    lagDokumentPdf(
                        any(),
                        anyOrNull(),
                    )
                } doReturn dokumentUtenMetadataVedtak(pdf = PdfA("brevbytes".toByteArray())).right()
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn null
            },
            dokumentHendelseRepo = mock {
                on { hentJournalpostIdForSakOgVedtakId(any(), any(), anyOrNull()) } doReturn null
            },
        )
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.FantIkkeJournalpostIdKnyttetTilVedtaket.left()

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = Saksnummer(12345676),
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        verify(mocks.dokumentHendelseRepo).hentJournalpostIdForSakOgVedtakId(any(), any(), anyOrNull())
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Kunne ikke oversende til klageinstans (client feil)`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val journalpostIdKnyttetTilVedtakDetKlagePå = JournalpostId("journalpostIdKnyttetTilVedtakDetKlagePå")
        val pdf = PdfA("brevbytes".toByteArray())
        val dokumentUtenMetadataVedtak = dokumentUtenMetadataInformasjonAnnet(
            pdf = pdf,
            tittel = "test-dokument-informasjon-annet",
        )
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadataVedtak.right()
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn journalpostIdKnyttetTilVedtakDetKlagePå
            },
            klageClient = mock {
                on { sendTilKlageinstans(any(), any(), anyOrNull()) } doReturn KunneIkkeOversendeTilKlageinstans.left()
            },
        )
        val attestant = NavIdentBruker.Attestant("s2")
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ) shouldBe KunneIkkeOversendeKlage.KunneIkkeOversendeTilKlageinstans.left()

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = sak.saksnummer,
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        val expectedKlage = OversendtKlage(
            forrigeSteg = klage,
            attesteringer = Attesteringshistorikk.create(
                Attestering.Iverksatt(attestant = attestant, opprettet = fixedTidspunkt),
            ),
            klageinstanshendelser = Klageinstanshendelser.empty(),
            sakstype = klage.sakstype,
        )
        verify(mocks.klageClient).sendTilKlageinstans(
            klage = argThat { it shouldBe expectedKlage },
            journalpostIdForVedtak = argThat { it shouldBe journalpostIdKnyttetTilVedtakDetKlagePå },
            journalpostIdForVedtaksnotat = anyOrNull(),
        )
        verify(mocks.klageRepoMock).lagre(eq(expectedKlage), anyOrNull())
        verify(mocks.brevServiceMock).lagreDokument(
            argThat {
                it shouldBe Dokument.MedMetadata.Informasjon.Annet(
                    utenMetadata = dokumentUtenMetadataVedtak,
                    metadata = Dokument.Metadata(
                        sakId = sak.id,
                        søknadId = null,
                        vedtakId = null,
                        revurderingId = null,
                        klageId = klage.id.value,
                        journalpostId = null,
                        brevbestillingId = null,
                    ),
                    distribueringsadresse = null,
                )
            },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.vedtaksnotatJournalføringService).journalførHvisFinnes(
            sakId = argThat { it shouldBe sak.id },
            referanseId = argThat { it shouldBe klage.id.value },
            referanseType = argThat { it shouldBe ReferanseType.KLAGE },
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Ugyldig tilstandsovergang fra opprettet`() {
        opprettetKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra påbegynt vilkårsvurdering`() {
        påbegyntVilkårsvurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra utfylt vilkårsvurdering`() {
        utfyltVilkårsvurdertKlageTilVurdering().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra utfylt vilkårsvurdering avvist`() {
        utfyltAvvistVilkårsvurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra bekreftet vilkårsvurdering til vurdering`() {
        bekreftetVilkårsvurdertKlageTilVurdering().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra bekreftet vilkårsvurdering avvist`() {
        bekreftetAvvistVilkårsvurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra påbegynt vurdering`() {
        påbegyntVurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra utfylt vurdering`() {
        utfyltVurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra bekreftet vurdering`() {
        bekreftetVurdertKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang underkjent vurdering`() {
        underkjentKlageTilVurdering().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang underkjent vurdering avvist`() {
        underkjentAvvistKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra iverksatt`() {
        oversendtKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    @Test
    fun `Ugyldig tilstandsovergang fra avvist`() {
        iverksattAvvistKlage().also {
            verifiserUgyldigTilstandsovergang(
                sak = it.first,
                klage = it.second,
            )
        }
    }

    private fun verifiserUgyldigTilstandsovergang(sak: Sak, klage: Klage) {
        val mocks = KlageServiceMocks(
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
        )
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = NavIdentBruker.Attestant("attestant"),
        ) shouldBe KunneIkkeOversendeKlage.UgyldigTilstand(klage::class).left()

        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Skal kunne oversende en klage som er til attestering av typen opprettholdt`() {
        val (opprinneligSak, opprinneligKlage) = vurdertKlageTilAttestering()
        val nyTekst = "Brevtekst rettet av attestanten"
        val klage = opprinneligKlage.oppdaterFritekstTilBrev(nyTekst)
        val sak = opprinneligSak.oppdaterKlage(klage)
        val journalpostIdForVedtak = JournalpostId(UUID.randomUUID().toString())
        val observerMock: StatistikkEventObserver = mock { on { handle(any(), any()) }.then {} }
        val pdf = PdfA("brevbytes".toByteArray())
        val dokumentUtenMetadata = dokumentUtenMetadataInformasjonAnnet(
            pdf = pdf,
            tittel = "test-dokument-informasjon-annet",
        )
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
                on { defaultTransactionContext() } doReturn TestSessionFactory.transactionContext
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn journalpostIdForVedtak
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },

            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadata.right()
            },
            klageClient = mock {
                on { sendTilKlageinstans(any(), any(), anyOrNull()) } doReturn Unit.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            observer = observerMock,
        )
        val attestant = NavIdentBruker.Attestant("attestant")

        var expectedKlage: OversendtKlage?
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ).getOrElse { fail(it.toString()) }.also {
            expectedKlage = OversendtKlage(
                forrigeSteg = klage,
                attesteringer = Attesteringshistorikk.create(
                    Attestering.Iverksatt(attestant = attestant, opprettet = fixedTidspunkt),
                ),
                klageinstanshendelser = Klageinstanshendelser.empty(),
                sakstype = klage.sakstype,
            )
            it shouldBe expectedKlage
            verify(observerMock)
                .handle(
                    argThat { actual -> StatistikkEvent.Behandling.Klage.Oversendt(it) shouldBe actual },
                    any(),
                )
        }

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = nyTekst,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = klage.saksnummer,
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        verify(mocks.klageClient).sendTilKlageinstans(
            klage = argThat { it shouldBe expectedKlage },
            journalpostIdForVedtak = argThat { it shouldBe journalpostIdForVedtak },
            journalpostIdForVedtaksnotat = anyOrNull(),
        )
        verify(mocks.mottakerService).hentMottaker(
            argThat {
                it.referanseType == ReferanseTypeMottaker.KLAGE &&
                    it.referanseId == klage.id.value &&
                    it.brevtype == Brevtype.OVERSENDELSE_KA
            },
            argThat { it shouldBe sak.id },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.brevServiceMock).lagreDokument(
            argThat {
                it shouldBe Dokument.MedMetadata.Informasjon.Annet(
                    utenMetadata = dokumentUtenMetadata,
                    metadata = Dokument.Metadata(
                        sakId = sak.id,
                        søknadId = null,
                        vedtakId = null,
                        revurderingId = null,
                        klageId = klage.id.value,
                        journalpostId = null,
                        brevbestillingId = null,
                    ),
                    distribueringsadresse = null,
                )
            },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.klageRepoMock).lagre(
            argThat { it shouldBe expectedKlage },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.oppgaveService).lukkOppgave(
            argThat { it shouldBe klage.oppgaveId },
            argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
        )
        verify(mocks.vedtaksnotatJournalføringService).journalførHvisFinnes(
            sakId = argThat { it shouldBe sak.id },
            referanseId = argThat { it shouldBe klage.id.value },
            referanseType = argThat { it shouldBe ReferanseType.KLAGE },
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Skal kunne oversende en klage med dødsbo som mottaker`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val journalpostIdForVedtak = JournalpostId(UUID.randomUUID().toString())
        val observerMock: StatistikkEventObserver = mock { on { handle(any(), any()) }.then {} }
        val pdf = PdfA("brevbytes".toByteArray())
        val dokumentUtenMetadata = dokumentUtenMetadataInformasjonAnnet(
            pdf = pdf,
            tittel = "test-dokument-informasjon-annet",
        )
        val lagreRequest = lagreMottakerRequest(klage.id.value)
        val dødsboMottaker = lagreRequest.toDomain(sak.id)
            .getOrElse { error("Ugyldige testdata: $it") }

        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
                on { defaultTransactionContext() } doReturn TestSessionFactory.transactionContext
            },
            personService = mock {
                on { hentPerson(any(), any()) } doReturn person(dødsdato = LocalDate.of(2024, 1, 1)).right()
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn journalpostIdForVedtak
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadata.right()
            },
            klageClient = mock {
                on { sendTilKlageinstans(any(), any(), anyOrNull()) } doReturn Unit.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            mottakerService = mock {
                on { hentMottaker(any(), any(), anyOrNull()) } doReturn null.right()
                on {
                    hentMottaker(
                        mottakerIdentifikator = org.mockito.kotlin.argThat<MottakerIdentifikator> {
                            referanseType == ReferanseTypeMottaker.DØDSBO_KLAGE &&
                                referanseId == klage.id.value &&
                                brevtype == Brevtype.OVERSENDELSE_KA
                        },
                        sakId = any(),
                        transactionContext = anyOrNull(),
                    )
                } doReturn dødsboMottaker.right()
            },
            observer = observerMock,
        )
        val attestant = NavIdentBruker.Attestant("attestant")

        var expectedKlage: OversendtKlage?
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ).getOrElse { fail(it.toString()) }.also {
            expectedKlage = OversendtKlage(
                forrigeSteg = klage,
                attesteringer = Attesteringshistorikk.create(
                    Attestering.Iverksatt(attestant = attestant, opprettet = fixedTidspunkt),
                ),
                klageinstanshendelser = Klageinstanshendelser.empty(),
                sakstype = klage.sakstype,
            )
            it shouldBe expectedKlage
            verify(observerMock)
                .handle(
                    argThat { actual -> StatistikkEvent.Behandling.Klage.Oversendt(it) shouldBe actual },
                    any(),
                )
        }

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = klage.saksnummer,
                    dødsbo = true,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        verify(mocks.klageClient).sendTilKlageinstans(
            klage = argThat { it shouldBe expectedKlage },
            journalpostIdForVedtak = argThat { it shouldBe journalpostIdForVedtak },
            journalpostIdForVedtaksnotat = anyOrNull(),
        )
        verify(mocks.mottakerService).hentMottaker(
            argThat {
                it.referanseType == ReferanseTypeMottaker.KLAGE &&
                    it.referanseId == klage.id.value &&
                    it.brevtype == Brevtype.OVERSENDELSE_KA
            },
            argThat { it shouldBe sak.id },
            isNull(),
        )
        verify(mocks.mottakerService).hentMottaker(
            org.mockito.kotlin.argThat {
                referanseType == ReferanseTypeMottaker.DØDSBO_KLAGE &&
                    referanseId == klage.id.value &&
                    brevtype == Brevtype.OVERSENDELSE_KA
            },
            eq(sak.id),
            anyOrNull(),
        )
        verify(mocks.brevServiceMock).lagreDokument(
            argThat {
                it shouldBe Dokument.MedMetadata.Informasjon.Annet(
                    utenMetadata = dokumentUtenMetadata,
                    metadata = Dokument.Metadata(
                        sakId = sak.id,
                        søknadId = null,
                        vedtakId = null,
                        revurderingId = null,
                        klageId = klage.id.value,
                        journalpostId = null,
                        brevbestillingId = null,
                    ),
                    distribueringsadresse = dødsboMottaker.adresse,
                ).copy(
                    ekstraMottaker = "01010112345",
                    navnEkstraMottaker = dødsboMottaker.navn,
                )
            },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.klageRepoMock).lagre(
            argThat { it shouldBe expectedKlage },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.oppgaveService).lukkOppgave(
            argThat { it shouldBe klage.oppgaveId },
            argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
        )
        verify(mocks.vedtaksnotatJournalføringService).journalførHvisFinnes(
            sakId = argThat { it shouldBe sak.id },
            referanseId = argThat { it shouldBe klage.id.value },
            referanseType = argThat { it shouldBe ReferanseType.KLAGE },
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Skal ikke kunne oversende en klage når dødsbomottaker mangler`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val mocks = KlageServiceMocks(
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            personService = mock {
                on { hentPerson(any(), any()) } doReturn person(dødsdato = LocalDate.of(2024, 1, 1)).right()
            },
        )

        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = NavIdentBruker.Attestant("attestant"),
        ) shouldBe KunneIkkeOversendeKlage.ManglerDødsboMottaker.left()

        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.mottakerService).hentMottaker(
            org.mockito.kotlin.argThat {
                referanseType == ReferanseTypeMottaker.DØDSBO_KLAGE &&
                    referanseId == klage.id.value &&
                    brevtype == Brevtype.OVERSENDELSE_KA
            },
            eq(sak.id),
            anyOrNull(),
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `Skal kunne oversende en klage som er til attestering av typen delvis omgjøring`() {
        val vedtaksvurdering: VurderingerTilKlage.Vedtaksvurdering = VurderingerTilKlage.Vedtaksvurdering.createDelvisEllerOpprettholdelse(
            hjemler = Klagehjemler.tryCreate(listOf(Hjemmel.SU_PARAGRAF_3, Hjemmel.SU_PARAGRAF_4)).getOrFail(),
            klagenotat = "klagenotat",
            erOppretthold = false,
        ).getOrFail()

        val (sak, klage) = vurdertKlageTilAttestering(vedtaksvurdering = vedtaksvurdering)
        val journalpostIdForVedtak = JournalpostId(UUID.randomUUID().toString())

        val observerMock: StatistikkEventObserver = mock { on { handle(any(), any()) }.then {} }
        val pdf = PdfA("brevbytes".toByteArray())
        val dokumentUtenMetadata = dokumentUtenMetadataInformasjonAnnet(
            pdf = pdf,
            tittel = "test-dokument-informasjon-annet",
        )
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
                on { defaultTransactionContext() } doReturn TestSessionFactory.transactionContext
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn journalpostIdForVedtak
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },

            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadata.right()
            },
            klageClient = mock {
                on { sendTilKlageinstans(any(), any(), anyOrNull()) } doReturn Unit.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            observer = observerMock,
        )
        val attestant = NavIdentBruker.Attestant("attestant")

        var expectedKlage: OversendtKlage?
        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ).getOrElse { fail(it.toString()) }.also {
            expectedKlage = OversendtKlage(
                forrigeSteg = klage,
                attesteringer = Attesteringshistorikk.create(
                    Attestering.Iverksatt(attestant = attestant, opprettet = fixedTidspunkt),
                ),
                klageinstanshendelser = Klageinstanshendelser.empty(),
                sakstype = klage.sakstype,
            )
            it shouldBe expectedKlage
            verify(observerMock)
                .handle(
                    argThat { actual -> StatistikkEvent.Behandling.Klage.Oversendt(it) shouldBe actual },
                    any(),
                )
        }

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = klage.saksnummer,
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        verify(mocks.klageClient).sendTilKlageinstans(
            klage = argThat { it shouldBe expectedKlage },
            journalpostIdForVedtak = argThat { it shouldBe journalpostIdForVedtak },
            journalpostIdForVedtaksnotat = anyOrNull(),
        )
        verify(mocks.mottakerService).hentMottaker(
            argThat {
                it.referanseType == ReferanseTypeMottaker.KLAGE &&
                    it.referanseId == klage.id.value &&
                    it.brevtype == Brevtype.OVERSENDELSE_KA
            },
            argThat { it shouldBe sak.id },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.brevServiceMock).lagreDokument(
            argThat {
                it shouldBe Dokument.MedMetadata.Informasjon.Annet(
                    utenMetadata = dokumentUtenMetadata,
                    metadata = Dokument.Metadata(
                        sakId = sak.id,
                        søknadId = null,
                        vedtakId = null,
                        revurderingId = null,
                        klageId = klage.id.value,
                        journalpostId = null,
                        brevbestillingId = null,
                    ),
                    distribueringsadresse = null,
                )
            },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.klageRepoMock).lagre(
            argThat { it shouldBe expectedKlage },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.oppgaveService).lukkOppgave(
            argThat { it shouldBe klage.oppgaveId },
            argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
        )
        verify(mocks.vedtaksnotatJournalføringService).journalførHvisFinnes(
            sakId = argThat { it shouldBe sak.id },
            referanseId = argThat { it shouldBe klage.id.value },
            referanseType = argThat { it shouldBe ReferanseType.KLAGE },
        )
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `vedtaksnotat journalpostId sendes med til Kabal ved oversending`() {
        val (sak, klage) = vurdertKlageTilAttestering()
        val journalpostIdForVedtak = JournalpostId(UUID.randomUUID().toString())
        val journalpostIdForVedtaksnotat = JournalpostId(UUID.randomUUID().toString())
        val observerMock: StatistikkEventObserver = mock { on { handle(any(), any()) }.then {} }
        val pdf = PdfA("brevbytes".toByteArray())
        val dokumentUtenMetadata = dokumentUtenMetadataInformasjonAnnet(
            pdf = pdf,
            tittel = "test-dokument-informasjon-annet",
        )
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentVedtaksbrevDatoSomDetKlagesPå(any()) } doReturn 1.januar(2021)
                on { defaultTransactionContext() } doReturn TestSessionFactory.transactionContext
            },
            vedtakServiceMock = mock {
                on { hentJournalpostId(any()) } doReturn journalpostIdForVedtak
            },
            sakServiceMock = mock {
                on { hentSak(any<UUID>()) } doReturn sak.right()
            },
            brevServiceMock = mock {
                on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadata.right()
            },
            klageClient = mock {
                on { sendTilKlageinstans(any(), any(), anyOrNull()) } doReturn Unit.right()
            },
            oppgaveService = mock {
                on { lukkOppgave(any(), any()) } doReturn nyOppgaveHttpKallResponse().right()
            },
            observer = observerMock,
            vedtaksnotatJournalføringService = mock {
                on { journalførHvisFinnes(any(), any(), any()) } doReturn journalpostIdForVedtaksnotat
            },
        )
        val attestant = NavIdentBruker.Attestant("attestant")

        mocks.service.oversend(
            sakId = sak.id,
            klageId = klage.id,
            attestant = attestant,
        ).getOrElse { fail(it.toString()) }

        var expectedKlage: OversendtKlage?
        expectedKlage = OversendtKlage(
            forrigeSteg = klage,
            attesteringer = Attesteringshistorikk.create(
                Attestering.Iverksatt(attestant = attestant, opprettet = fixedTidspunkt),
            ),
            klageinstanshendelser = Klageinstanshendelser.empty(),
            sakstype = klage.sakstype,
        )

        verify(mocks.klageRepoMock).hentVedtaksbrevDatoSomDetKlagesPå(argThat { it shouldBe klage.id })
        verify(mocks.sakServiceMock).hentSak(argThat<UUID> { it shouldBe sak.id })
        verify(mocks.brevServiceMock).lagDokumentPdf(
            argThat {
                it shouldBe KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
                    fødselsnummer = sak.fnr,
                    sakstype = Sakstype.UFØRE,
                    saksbehandler = klage.saksbehandler,
                    attestant = attestant,
                    fritekst = klage.fritekstTilVedtaksbrev,
                    klageDato = 15.januar(2021),
                    vedtaksbrevDato = 1.januar(2021),
                    saksnummer = klage.saksnummer,
                    dødsbo = false,
                )
            },
            anyOrNull(),
        )
        verify(mocks.vedtakServiceMock).hentJournalpostId(argThat { it shouldBe klage.vilkårsvurderinger.vedtakId })
        verify(mocks.klageClient).sendTilKlageinstans(
            klage = argThat { it shouldBe expectedKlage },
            journalpostIdForVedtak = argThat { it shouldBe journalpostIdForVedtak },
            journalpostIdForVedtaksnotat = argThat { it shouldBe journalpostIdForVedtaksnotat },
        )
        verify(mocks.vedtaksnotatJournalføringService).journalførHvisFinnes(
            sakId = argThat { it shouldBe sak.id },
            referanseId = argThat { it shouldBe klage.id.value },
            referanseType = argThat { it shouldBe ReferanseType.KLAGE },
        )
        verify(mocks.klageRepoMock).lagre(
            argThat { it shouldBe expectedKlage },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.brevServiceMock).lagreDokument(
            argThat {
                it shouldBe Dokument.MedMetadata.Informasjon.Annet(
                    utenMetadata = dokumentUtenMetadata,
                    metadata = Dokument.Metadata(
                        sakId = sak.id,
                        søknadId = null,
                        vedtakId = null,
                        revurderingId = null,
                        klageId = klage.id.value,
                        journalpostId = null,
                        brevbestillingId = null,
                    ),
                    distribueringsadresse = null,
                )
            },
            argThat { it shouldBe TestSessionFactory.transactionContext },
        )
        verify(mocks.oppgaveService).lukkOppgave(
            argThat { it shouldBe klage.oppgaveId },
            argThat { it shouldBe OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(attestant.navIdent) },
        )
        verify(observerMock).handle(
            argThat { actual -> StatistikkEvent.Behandling.Klage.Oversendt(expectedKlage) shouldBe actual },
            any(),
        )
        mocks.verifyNoMoreInteractions()
    }
}
private fun lagreMottakerRequest(referanseId: UUID): LagreMottaker {
    return LagreMottaker(
        navn = "Test Testesen",
        foedselsnummer = "01010112345",
        orgnummer = null,
        adresse = DistribueringsadresseRequest(
            adresselinje1 = "Testveien 1",
            adresselinje2 = null,
            adresselinje3 = null,
            postnummer = "1234",
            poststed = "OSLO",
        ),
        referanseId = referanseId.toString(),
        referanseType = ReferanseTypeMottaker.DØDSBO_KLAGE.name,
        brevtype = Brevtype.OVERSENDELSE_KA.name,
    )
}
