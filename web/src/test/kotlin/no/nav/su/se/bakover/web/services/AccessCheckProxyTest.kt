package no.nav.su.se.bakover.web.services

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dokument.domain.brev.BrevService
import dokument.domain.brev.HentDokumenterForIdType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.AktørId
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.fritekst.FritekstType
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingId
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingId
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingService
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.service.historisk.revurdering.HistoriskInfotrygdRevurderingService
import no.nav.su.se.bakover.service.klage.KlageService
import no.nav.su.se.bakover.service.søknadsbehandling.SøknadsbehandlingServices
import no.nav.su.se.bakover.test.argShouldBe
import no.nav.su.se.bakover.test.avvistKlageTilAttestering
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.generer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import person.domain.BorPåAdresse
import person.domain.KunneIkkeHenteBorPåAdresse
import person.domain.KunneIkkeHentePerson
import person.domain.PersonRepo
import person.domain.PersonService
import person.domain.PersonerOgSakstype
import tilbakekreving.domain.TilbakekrevingsbehandlingId
import tilbakekreving.domain.TilbakekrevingsbehandlingRepo
import økonomi.domain.utbetaling.Utbetalinger
import java.util.UUID

internal class AccessCheckProxyTest {
    private val services = Services(
        avstemming = mock(),
        utbetaling = mock(),
        sak = mock(),
        søknad = mock(),
        brev = mock(),
        fritekstService = mock(),
        lukkSøknad = mock(),
        oppgave = mock(),
        person = mock(),
        søknadsbehandling = SøknadsbehandlingServices(mock(), mock()),
        ferdigstillVedtak = mock(),
        revurdering = mock(),
        stansYtelse = mock(),
        gjenopptaYtelse = mock(),
        vedtakService = mock(),
        nøkkeltallService = mock(),
        avslåSøknadManglendeDokumentasjonService = mock(),
        klageService = mock(),
        klageinstanshendelseService = mock(),
        journalpostAdresseService = mock(),
        sendPåminnelserOmNyStønadsperiodeService = mock(),
        skatteService = mock(),
        kontrollsamtaleSetup = mock(),
        resendStatistikkhendelserService = mock(),
        personhendelseService = mock(),
        stønadStatistikkJobService = mock(),
        fradragsjobbenService = mock(),
        sakstatistikkBigQueryService = mock(),
        statistikkVisningService = mock(),
        fritekstAvslagService = mock(),
        søknadStatistikkService = mock(),
        mottakerService = mock(),
        kontrollsamtaleDriftOversiktService = mock(),
        reguleringRetryService = mock(),
        reguleringManuellService = mock(),
        reguleringGrunnbeløpAutomatiskService = mock(),
        reguleringStatusUteståendeService = mock(),
        regoppslagService = mock(),
        supstonadHistoriskService = mock(),
        historiskInfotrygdRevurderingService = mock(),
        notatService = mock(),
        kontrollsamtaleNotatService = mock(),
        reguleringService = mock(),
        omregningAldersFradragAutomatiskService = mock(),
        sakService = mock(),
    )

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `brevredigering krever persontilgang`(harTilgang: Boolean) {
        val klage = avvistKlageTilAttestering().second
        val attestant = NavIdentBruker.Attestant("annen-attestant")
        val fritekst = "Rettet brevtekst"
        val oppdatertKlage = klage.oppdaterFritekstTilBrev(fritekst)
        val tilgang = if (harTilgang) {
            Unit.right()
        } else {
            KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
        }

        val personRepo = mock<PersonRepo> {
            on { hentFnrForKlage(klage.id.value) } doReturn
                PersonerOgSakstype(klage.sakstype, listOf(klage.fnr))
        }
        val personService = mock<PersonService> {
            on { sjekkTilgangTilPerson(klage.fnr, klage.sakstype) } doReturn tilgang
        }
        val klageService = mock<KlageService> {
            on {
                oppdaterFritekstTilBrev(
                    klage.sakId,
                    klage.id,
                    attestant,
                    fritekst,
                )
            } doReturn oppdatertKlage.right()
        }
        val proxied = AccessCheckProxy(
            personRepo = personRepo,
            services = services.copy(
                person = personService,
                klageService = klageService,
            ),
            tilbakekrevingsbehandlingRepo = mock(),
        ).proxy()

        if (harTilgang) {
            proxied.klageService.oppdaterFritekstTilBrev(
                klage.sakId,
                klage.id,
                attestant,
                fritekst,
            ) shouldBe oppdatertKlage.right()

            verify(klageService).oppdaterFritekstTilBrev(
                klage.sakId,
                klage.id,
                attestant,
                fritekst,
            )
        } else {
            shouldThrow<Tilgangssjekkfeil> {
                proxied.klageService.oppdaterFritekstTilBrev(
                    klage.sakId,
                    klage.id,
                    attestant,
                    fritekst,
                )
            }
            verifyNoInteractions(klageService)
        }

        verify(personRepo).hentFnrForKlage(klage.id.value)
        verify(personService).sjekkTilgangTilPerson(klage.fnr, klage.sakstype)
        verifyNoMoreInteractions(personRepo, personService, klageService)
    }

    @ParameterizedTest
    @EnumSource(
        value = FritekstType::class,
        names = ["FORHÅNDSVARSEL_TILBAKEKREVING", "VEDTAKSBREV_TILBAKEKREVING", "NOTAT_TILBAKEKREVING"],
    )
    fun `sletting av tilbakekrevingsfritekst krever kobling til saken`(type: FritekstType) {
        listOf(false, true).forEach { tilhørerSak ->
            val sakId = UUID.randomUUID()
            val behandlingId = TilbakekrevingsbehandlingId.generer()
            val fnr = Fnr.generer()
            val sakstype = Sakstype.UFØRE
            val personRepo = mock<PersonRepo> {
                on { hentFnrOgSaktypeForSak(sakId) } doReturn PersonerOgSakstype(sakstype, listOf(fnr))
            }
            val personService = mock<PersonService> {
                on { sjekkTilgangTilPerson(fnr, sakstype) } doReturn Unit.right()
            }
            val tilbakekrevingRepo = mock<TilbakekrevingsbehandlingRepo> {
                on { tilhørerSak(sakId, behandlingId) } doReturn tilhørerSak
            }
            val fritekstService = mock<FritekstService> {
                on { slettFritekst(behandlingId.value, type, sakId) } doReturn Unit.right()
            }
            val proxied = AccessCheckProxy(
                personRepo = personRepo,
                services = services.copy(person = personService, fritekstService = fritekstService),
                tilbakekrevingsbehandlingRepo = tilbakekrevingRepo,
            ).proxy()

            if (tilhørerSak) {
                proxied.fritekstService.slettFritekst(behandlingId.value, type, sakId) shouldBe Unit.right()
                verify(fritekstService).slettFritekst(behandlingId.value, type, sakId)
            } else {
                shouldThrow<FritekstreferanseIkkePåSak> {
                    proxied.fritekstService.slettFritekst(behandlingId.value, type, sakId)
                }
                verifyNoInteractions(fritekstService)
            }
            verify(personRepo).hentFnrOgSaktypeForSak(sakId)
            verify(personService).sjekkTilgangTilPerson(fnr, sakstype)
            verify(tilbakekrevingRepo).tilhørerSak(sakId, behandlingId)
            verifyNoMoreInteractions(personRepo, personService, tilbakekrevingRepo, fritekstService)
        }
    }

    @Test
    fun `historiske dokumentoppslag kontrollerer sakstilgang uten ordinart revurderingsoppslag`() {
        listOf(false, true).forEach { harTilgang ->
            val sakId = UUID.randomUUID()
            val fnr = Fnr.generer()
            val id = HistoriskInfotrygdRevurderingId.generer()
            val behandling = mock<HistoriskInfotrygdRevurdering> {
                on { this.sakId } doReturn sakId
            }
            val historiskService = mock<HistoriskInfotrygdRevurderingService> {
                on { hent(id) } doReturn behandling
            }
            val personRepo = mock<PersonRepo> {
                on { hentFnrOgSaktypeForSak(sakId) } doReturn PersonerOgSakstype(Sakstype.ALDER, listOf(fnr))
            }
            val tilgang: Either<KunneIkkeHentePerson, Unit> =
                if (harTilgang) Unit.right() else KunneIkkeHentePerson.IkkeTilgangTilPerson.left()
            val person = mock<PersonService> {
                on { sjekkTilgangTilPerson(fnr, Sakstype.ALDER) } doReturn tilgang
            }
            val brev = mock<BrevService> {
                on { hentDokumenterFor(any()) } doReturn emptyList()
            }
            val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = personRepo,
                services = services.copy(
                    historiskInfotrygdRevurderingService = historiskService,
                    person = person,
                    brev = brev,
                ),
            ).proxy()
            val request = HentDokumenterForIdType.HentDokumenterForHistoriskInfotrygdRevurdering(id.value)
            if (harTilgang) {
                proxied.brev.hentDokumenterFor(request) shouldBe emptyList()
                verify(brev).hentDokumenterFor(request)
            } else {
                shouldThrow<Tilgangssjekkfeil> { proxied.brev.hentDokumenterFor(request) }
                verifyNoInteractions(brev)
            }
            verify(person).sjekkTilgangTilPerson(fnr, Sakstype.ALDER)
            verify(personRepo).hentFnrOgSaktypeForSak(sakId)
            verifyNoMoreInteractions(personRepo)
        }
    }

    @Test
    fun `manglende historisk behandling avbryter dokumentoppslag`() {
        val brev = mock<BrevService>()
        val proxied = AccessCheckProxy(
            tilbakekrevingsbehandlingRepo = mock(),
            personRepo = mock(),
            services = services.copy(brev = brev),
        ).proxy()
        shouldThrow<IllegalStateException> {
            proxied.brev.hentDokumenterFor(
                HentDokumenterForIdType.HentDokumenterForHistoriskInfotrygdRevurdering(UUID.randomUUID()),
            )
        }
        verifyNoInteractions(brev)
    }

    @Nested
    inner class `Kaster feil når PDL sier at man ikke har tilgang` {
        @Test
        fun `Når man gjør oppslag på fnr`() {
            val fnr = Fnr.generer()
            val sakId = UUID.randomUUID()

            val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = mock {
                    on {
                        hentFnrOgSaktypeForSak(sakId)
                    } doReturn PersonerOgSakstype(Sakstype.UFØRE, listOf(fnr))
                },
                services = services.copy(
                    sak = mock {
                        on {
                            hentSak(fnr, Sakstype.UFØRE)
                        } doReturn Either.Right(
                            Sak(
                                id = sakId,
                                saksnummer = Saksnummer(2021),
                                opprettet = fixedTidspunkt,
                                fnr = fnr,
                                utbetalinger = Utbetalinger(),
                                type = Sakstype.UFØRE,
                                versjon = Hendelsesversjon(1),
                                uteståendeKravgrunnlag = null,
                            ),
                        )
                    },
                    person = object : PersonService {
                        override fun hentPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSystembruker(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentAktørIdMedSystembruker(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHentePerson, AktørId> =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentFnrForSak(sakId: UUID) = PersonerOgSakstype(Sakstype.UFØRE, emptyList())
                        override fun borPåAdresse(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> =
                            Either.Left(KunneIkkeHenteBorPåAdresse.Ukjent)
                    },
                ),
            ).proxy()

            shouldThrow<Tilgangssjekkfeil>
            { proxied.sak.hentSak(fnr, Sakstype.UFØRE) }
        }

        @Test
        fun `Når man gjør oppslag på sakId`() {
            val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = mock {
                    on { hentFnrOgSaktypeForSak(any()) } doReturn PersonerOgSakstype(
                        Sakstype.UFØRE,
                        listOf(Fnr.generer()),
                    )
                },
                services = services.copy(
                    person = object : PersonService {
                        override fun hentPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSystembruker(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentAktørIdMedSystembruker(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHentePerson, AktørId> =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentFnrForSak(sakId: UUID) = PersonerOgSakstype(Sakstype.UFØRE, emptyList())

                        override fun borPåAdresse(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> =
                            Either.Left(KunneIkkeHenteBorPåAdresse.Ukjent)
                    },
                ),
            ).proxy()

            shouldThrow<Tilgangssjekkfeil> { proxied.sak.hentSak(UUID.randomUUID()) }
        }

        @Test
        fun `Når man gjør oppslag på søknadId`() {
            val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = mock {
                    on { hentFnrForSøknad(any()) } doReturn PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                },
                services = services.copy(
                    person = object : PersonService {
                        override fun hentPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSystembruker(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentAktørIdMedSystembruker(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHentePerson, AktørId> =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentFnrForSak(sakId: UUID) = PersonerOgSakstype(Sakstype.UFØRE, emptyList())

                        override fun borPåAdresse(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> =
                            Either.Left(KunneIkkeHenteBorPåAdresse.Ukjent)
                    },
                ),
            ).proxy()

            shouldThrow<Tilgangssjekkfeil> { proxied.søknad.hentSøknad(UUID.randomUUID()) }
        }

        @Test
        fun `Når man gjør oppslag på behandlingId`() {
            val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = mock {
                    on { hentFnrForBehandling(any()) } doReturn PersonerOgSakstype(
                        Sakstype.UFØRE,
                        listOf(Fnr.generer()),
                    )
                },
                services = services.copy(
                    person = object : PersonService {
                        override fun hentPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSkjermingOgKontaktinfo(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentPersonMedSystembruker(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentAktørIdMedSystembruker(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHentePerson, AktørId> =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) =
                            Either.Left(KunneIkkeHentePerson.IkkeTilgangTilPerson)

                        override fun hentFnrForSak(sakId: UUID) = PersonerOgSakstype(Sakstype.UFØRE, emptyList())

                        override fun borPåAdresse(
                            fnr: Fnr,
                            sakstype: Sakstype,
                        ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> =
                            Either.Left(KunneIkkeHenteBorPåAdresse.Ukjent)
                    },
                ),
            ).proxy()

            shouldThrow<Tilgangssjekkfeil> {
                proxied.søknadsbehandling.søknadsbehandlingService.hent(
                    SøknadsbehandlingService.HentRequest(SøknadsbehandlingId.generer()),
                )
            }
        }

        @Nested
        inner class `Kaller videre til underliggende service` {
            private val fnr = Fnr.generer()

            private val servicesReturningSak = services.copy(
                sak = mock {
                    on {
                        hentSak(fnr, Sakstype.UFØRE)
                    } doReturn Either.Right(
                        Sak(
                            id = UUID.randomUUID(),
                            saksnummer = Saksnummer(2021),
                            opprettet = fixedTidspunkt,
                            fnr = fnr,
                            utbetalinger = Utbetalinger(),
                            type = Sakstype.UFØRE,
                            versjon = Hendelsesversjon(1),
                            uteståendeKravgrunnlag = null,
                        ),
                    )
                },
            )
            private val proxied = AccessCheckProxy(
                tilbakekrevingsbehandlingRepo = mock(),
                personRepo = object : PersonRepo {
                    override fun hentFnrOgSaktypeForSak(sakId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForSøknad(søknadId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForBehandling(behandlingId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForUtbetaling(utbetalingId: UUID30): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForRevurdering(revurderingId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForRegulering(reguleringId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForVedtak(vedtakId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }

                    override fun hentFnrForKlage(klageId: UUID): PersonerOgSakstype {
                        return PersonerOgSakstype(Sakstype.UFØRE, listOf(Fnr.generer()))
                    }
                },
                services = servicesReturningSak.copy(
                    person = mock {
                        on { sjekkTilgangTilPerson(any(), any()) } doReturn Unit.right()
                    },
                ),
            ).proxy()

            @Test
            fun `Når man gjør oppslag på fnr`() {
                proxied.sak.hentSak(fnr, Sakstype.UFØRE)
                verify(servicesReturningSak.sak).hentSak(fnr = argShouldBe(fnr), type = argShouldBe(Sakstype.UFØRE))
            }

            @Test
            fun `Når man gjør oppslag på sakId`() {
                val id = UUID.randomUUID()
                proxied.sak.hentSak(id)
                verify(servicesReturningSak.sak).hentSak(sakId = id)
            }

            @Test
            fun `Når man gjør oppslag på søknadId`() {
                val id = UUID.randomUUID()
                proxied.søknad.hentSøknad(id)
                verify(servicesReturningSak.søknad).hentSøknad(søknadId = id)
            }

            @Test
            fun `Når man gjør oppslag på behandlingId`() {
                val id = SøknadsbehandlingId.generer()
                proxied.søknadsbehandling.søknadsbehandlingService.hent(SøknadsbehandlingService.HentRequest(id))
                verify(servicesReturningSak.søknadsbehandling.søknadsbehandlingService).hent(
                    SøknadsbehandlingService.HentRequest(id),
                )
            }
        }
    }
}
