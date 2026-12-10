package no.nav.su.se.bakover.service.kontrollsamtalenotat

import arrow.core.right
import dokument.domain.forsteside.PostForstesideResponse
import dokument.domain.generer.bygger.PdfBestilling
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.common.tid.periode.år
import no.nav.su.se.bakover.domain.kontrollnotat.KontrollsamtaleNotat
import no.nav.su.se.bakover.domain.kontrollnotat.KontrollsamtaleNotatRepo
import no.nav.su.se.bakover.domain.oppgave.OppgaveConfig
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.kontrollsamtale.application.kontrollnotat.KontrollsamtaleNotatServiceImpl
import no.nav.su.se.bakover.oppgave.domain.OppgaveHttpKallResponse
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.generer
import no.nav.su.se.bakover.test.person
import no.nav.su.se.bakover.test.utbetaling.utbetalingerNy
import no.nav.su.se.bakover.test.utbetaling.utbetalingerOpphør
import no.nav.su.se.bakover.test.utbetaling.utbetalingerReaktivering
import no.nav.su.se.bakover.test.utbetaling.utbetalingerStans
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import økonomi.application.utbetaling.UtbetalingService
import økonomi.domain.utbetaling.Utbetalinger
import java.time.LocalDate
import java.util.UUID

internal class KontrollsamtaleNotatServiceImplTest {

    private val sakId = UUID.randomUUID()
    private val kontrollnotatId = UUID.randomUUID()
    private val fnr = Fnr.generer()
    private val utbetalingService = mock<UtbetalingService>()

    @ParameterizedTest
    @MethodSource("utbetalingstilfeller")
    fun `oppretter bare gosys oppgave når siste utbetalingslinje er stans`(
        utbetalinger: Utbetalinger,
        antallOppgaver: Int,
    ) {
        val sakInfo = SakInfo(
            sakId = sakId,
            saksnummer = Saksnummer(2021),
            fnr = fnr,
            type = Sakstype.UFØRE,
        )

        val journalpostId = JournalpostId("journalpostId")
        val pdfBytes =
            requireNotNull(javaClass.classLoader.getResourceAsStream("Foersteside.pdf")).use { it.readAllBytes() }

        val pdf = PdfA(pdfBytes)
        val forstesideResponse = PostForstesideResponse(
            foersteside = pdfBytes,
            løpenummer = "1234567890",
        )

        val sakService = mock<SakService> {
            on { hentSakInfo(sakId) } doReturn sakInfo.right()
        }

        val oppgaveService = mock<OppgaveService> {
            on { opprettOppgave(any()) } doReturn
                mock<OppgaveHttpKallResponse>().right()
        }

        val kontrollsamtaleNotat = KontrollsamtaleNotat(
            id = kontrollnotatId,
            sakId = sakId,
            opprettet = fixedTidspunkt,
            personligOppmøte = true,
            fullmaktOgLegeerklæring = null,
            originalPass = true,
            gyldigPass = true,
            harVærtUtenlands = false,
            utenlandsoppholdDatoer = emptyList(),
            harPlanerOmUtenlandsreise = false,
            planlagteUtenlandsreiseDatoer = emptyList(),
            reiseDokumentasjon = false,
            økonomiskSituasjon = false,
            andreForhold = false,
            skatteOpplysninger = false,
            fritekst = null,
        )
        val service = KontrollsamtaleNotatServiceImpl(
            sakService = sakService,
            personService = mock {
                on { hentPerson(any(), any()) } doReturn
                    person(fnr = fnr).right()
            },
            repository = mock {
                on { lagre(any(), any()) } doReturn true
                on { oppdaterJournalpostId(any(), any()) } doReturn true
            },

            pdfByggerKlient = mock {
                on { lagPdf(any<PdfBestilling>()) } doReturn pdf.right()
            },

            forstesideGeneratorService = mock {
                on { genererForKontrollnotat(any()) } doReturn forstesideResponse.right()
            },
            clock = fixedClock,
            journalførKontrollnotatClient = mock {
                on { journalførKontrollnotat(any()) } doReturn
                    journalpostId.right()
            },
            oppgaveService = oppgaveService,
            utbetalingService = mock {
                on { hentUtbetalingerForSakId(sakId) } doReturn utbetalinger
            },
        )
        service.lagre(
            sakId = sakId,
            kontrollsamtaleNotat = kontrollsamtaleNotat,
        ) shouldBe kontrollsamtaleNotat.right()

        verify(oppgaveService, times(antallOppgaver)).opprettOppgave(
            argThat { config ->
                config is OppgaveConfig.KontrollnotatUtenKontrollsamtale &&
                    config.saksnummer == sakInfo.saksnummer &&
                    config.fnr == sakInfo.fnr &&
                    config.sakstype == sakInfo.type &&
                    config.journalpostId == journalpostId
            },
        )
        verify(oppgaveService, never()).opprettOppgaveMedSystembruker(any())
        verifyNoMoreInteractions(oppgaveService)
    }

    @Test
    fun `oppretter ikke gosys oppgave når journalpost allerede er registrert`() {
        val sakInfo = SakInfo(
            sakId = sakId,
            saksnummer = Saksnummer(2021),
            fnr = fnr,
            type = Sakstype.UFØRE,
        )

        val journalpostId = JournalpostId("journalpostId")
        val pdfBytes =
            requireNotNull(javaClass.classLoader.getResourceAsStream("Foersteside.pdf")).use { it.readAllBytes() }

        val pdf = PdfA(pdfBytes)
        val forstesideResponse = PostForstesideResponse(
            foersteside = pdfBytes,
            løpenummer = "1234567890",
        )

        val sakService = mock<SakService> {
            on { hentSakInfo(sakId) } doReturn sakInfo.right()
        }

        val oppgaveService = mock<OppgaveService> {
            on { opprettOppgave(any()) } doReturn
                mock<OppgaveHttpKallResponse>().right()
        }

        val kontrollsamtaleNotat = KontrollsamtaleNotat(
            id = kontrollnotatId,
            sakId = sakId,
            opprettet = fixedTidspunkt,
            personligOppmøte = true,
            fullmaktOgLegeerklæring = null,
            originalPass = true,
            gyldigPass = true,
            harVærtUtenlands = false,
            utenlandsoppholdDatoer = emptyList(),
            harPlanerOmUtenlandsreise = false,
            planlagteUtenlandsreiseDatoer = emptyList(),
            reiseDokumentasjon = false,
            økonomiskSituasjon = false,
            andreForhold = false,
            skatteOpplysninger = false,
            fritekst = null,
        )
        val service = KontrollsamtaleNotatServiceImpl(
            sakService = sakService,
            personService = mock {
                on { hentPerson(any(), any()) } doReturn
                    person(fnr = fnr).right()
            },

            repository = mock {
                on { lagre(any(), any()) } doReturn true
                on { oppdaterJournalpostId(any(), any()) } doReturn false
            },
            pdfByggerKlient = mock {
                on { lagPdf(any<PdfBestilling>()) } doReturn pdf.right()
            },
            forstesideGeneratorService = mock {
                on { genererForKontrollnotat(any()) } doReturn forstesideResponse.right()
            },
            clock = fixedClock,
            journalførKontrollnotatClient = mock {
                on { journalførKontrollnotat(any()) } doReturn
                    journalpostId.right()
            },
            oppgaveService = oppgaveService,
            utbetalingService = utbetalingService,
        )
        service.lagre(
            sakId = sakId,
            kontrollsamtaleNotat = kontrollsamtaleNotat,
        )

        verify(oppgaveService, never()).opprettOppgave(any())
        verifyNoInteractions(utbetalingService)
    }

    @ParameterizedTest
    @MethodSource("utbetalingstilfeller")
    fun `oppretter bare gosys oppgave når siste utbetalingslinje er stans ved ny journalføring`(
        utbetalinger: Utbetalinger,
        antallOppgaver: Int,
    ) {
        val sakInfo = SakInfo(
            sakId = sakId,
            saksnummer = Saksnummer(2021),
            fnr = fnr,
            type = Sakstype.UFØRE,
        )

        val journalpostId = JournalpostId("journalpostId")
        val pdfBytes =
            requireNotNull(javaClass.classLoader.getResourceAsStream("Foersteside.pdf")).use { it.readAllBytes() }

        val pdf = PdfA(pdfBytes)
        val forstesideResponse = PostForstesideResponse(
            foersteside = pdfBytes,
            løpenummer = "1234567890",
        )

        val kontrollsamtaleNotat = KontrollsamtaleNotat(
            id = kontrollnotatId,
            sakId = sakId,
            opprettet = fixedTidspunkt,
            personligOppmøte = true,
            fullmaktOgLegeerklæring = null,
            originalPass = true,
            gyldigPass = true,
            harVærtUtenlands = false,
            utenlandsoppholdDatoer = emptyList(),
            harPlanerOmUtenlandsreise = false,
            planlagteUtenlandsreiseDatoer = emptyList(),
            reiseDokumentasjon = false,
            økonomiskSituasjon = false,
            andreForhold = false,
            skatteOpplysninger = false,
            fritekst = null,
        )

        val repository = mock<KontrollsamtaleNotatRepo> {
            on {
                hentUtenJournalpostId()
            } doReturn listOf(kontrollsamtaleNotat)
            on {
                oppdaterJournalpostId(any(), any())
            } doReturn true
        }

        val oppgaveService = mock<OppgaveService> {
            on { opprettOppgaveMedSystembruker(any()) } doReturn
                mock<OppgaveHttpKallResponse>().right()
        }

        val service = KontrollsamtaleNotatServiceImpl(
            sakService = mock {
                on { hentSakInfo(sakId) } doReturn sakInfo.right()
            },
            personService = mock {
                on { hentPersonMedSystembruker(any(), any()) } doReturn
                    person(fnr = fnr).right()
            },
            repository = repository,

            pdfByggerKlient = mock {
                on { lagPdf(any<PdfBestilling>()) } doReturn pdf.right()
            },
            forstesideGeneratorService = mock {
                on { genererForKontrollnotat(any()) } doReturn forstesideResponse.right()
            },
            clock = fixedClock,
            journalførKontrollnotatClient = mock {
                on { journalførKontrollnotat(any()) } doReturn
                    journalpostId.right()
            },
            oppgaveService = oppgaveService,
            utbetalingService = mock {
                on { hentUtbetalingerForSakId(sakId) } doReturn utbetalinger
            },
        )

        service.forsøkJournalpostPåNytt()

        verify(oppgaveService, times(antallOppgaver)).opprettOppgaveMedSystembruker(
            argThat { config ->
                config is OppgaveConfig.KontrollnotatUtenKontrollsamtale &&
                    config.saksnummer == sakInfo.saksnummer &&
                    config.fnr == sakInfo.fnr &&
                    config.sakstype == sakInfo.type &&
                    config.journalpostId == journalpostId
            },
        )
        verify(oppgaveService, never()).opprettOppgave(any())
        verifyNoMoreInteractions(oppgaveService)
    }

    @Test
    fun `oppretter ikke gosys oppgave ved forsøk på journalføring på nytt når journalpost allerede er registrert`() {
        val sakInfo = SakInfo(
            sakId = sakId,
            saksnummer = Saksnummer(2021),
            fnr = fnr,
            type = Sakstype.UFØRE,
        )

        val journalpostId = JournalpostId("journalpostId")
        val pdfBytes =
            requireNotNull(javaClass.classLoader.getResourceAsStream("Foersteside.pdf")).use { it.readAllBytes() }

        val pdf = PdfA(pdfBytes)
        val forstesideResponse = PostForstesideResponse(
            foersteside = pdfBytes,
            løpenummer = "1234567890",
        )

        val kontrollsamtaleNotat = KontrollsamtaleNotat(
            id = kontrollnotatId,
            sakId = sakId,
            opprettet = fixedTidspunkt,
            personligOppmøte = true,
            fullmaktOgLegeerklæring = null,
            originalPass = true,
            gyldigPass = true,
            harVærtUtenlands = false,
            utenlandsoppholdDatoer = emptyList(),
            harPlanerOmUtenlandsreise = false,
            planlagteUtenlandsreiseDatoer = emptyList(),
            reiseDokumentasjon = false,
            økonomiskSituasjon = false,
            andreForhold = false,
            skatteOpplysninger = false,
            fritekst = null,
        )

        val repository = mock<KontrollsamtaleNotatRepo> {
            on {
                hentUtenJournalpostId()
            } doReturn listOf(kontrollsamtaleNotat)
            on {
                oppdaterJournalpostId(any(), any())
            } doReturn false
        }

        val oppgaveService = mock<OppgaveService> {
            on { opprettOppgaveMedSystembruker(any()) } doReturn
                mock<OppgaveHttpKallResponse>().right()
        }

        val service = KontrollsamtaleNotatServiceImpl(
            sakService = mock {
                on { hentSakInfo(sakId) } doReturn sakInfo.right()
            },
            personService = mock {
                on { hentPersonMedSystembruker(any(), any()) } doReturn
                    person(fnr = fnr).right()
            },
            repository = repository,

            pdfByggerKlient = mock {
                on { lagPdf(any<PdfBestilling>()) } doReturn pdf.right()
            },
            forstesideGeneratorService = mock {
                on { genererForKontrollnotat(any()) } doReturn forstesideResponse.right()
            },
            clock = fixedClock,
            journalførKontrollnotatClient = mock {
                on { journalførKontrollnotat(any()) } doReturn
                    journalpostId.right()
            },
            oppgaveService = oppgaveService,
            utbetalingService = utbetalingService,
        )

        service.forsøkJournalpostPåNytt()

        verify(oppgaveService, never()).opprettOppgaveMedSystembruker(any())
        verifyNoInteractions(utbetalingService)
    }

    @Test
    fun `genererer pdf med felles kontrollnotatmodell`() {
        val sakInfo = SakInfo(
            sakId = sakId,
            saksnummer = Saksnummer(2021),
            fnr = fnr,
            type = Sakstype.UFØRE,
        )

        val journalpostId = JournalpostId("journalpostId")
        val pdfBytes =
            requireNotNull(javaClass.classLoader.getResourceAsStream("Foersteside.pdf")).use { it.readAllBytes() }

        val pdf = PdfA(pdfBytes)
        val forstesideResponse = PostForstesideResponse(
            foersteside = pdfBytes,
            løpenummer = "1234567890",
        )

        val sakService = mock<SakService> {
            on { hentSakInfo(sakId) } doReturn sakInfo.right()
        }

        val oppgaveService = mock<OppgaveService> {
            on { opprettOppgave(any()) } doReturn
                mock<OppgaveHttpKallResponse>().right()
        }

        val kontrollsamtaleNotat = KontrollsamtaleNotat(
            id = kontrollnotatId,
            sakId = sakId,
            opprettet = fixedTidspunkt,
            personligOppmøte = true,
            fullmaktOgLegeerklæring = null,
            originalPass = true,
            gyldigPass = true,
            harVærtUtenlands = false,
            utenlandsoppholdDatoer = emptyList(),
            harPlanerOmUtenlandsreise = false,
            planlagteUtenlandsreiseDatoer = emptyList(),
            reiseDokumentasjon = false,
            økonomiskSituasjon = false,
            andreForhold = false,
            skatteOpplysninger = false,
            fritekst = null,
        )
        val service = KontrollsamtaleNotatServiceImpl(
            sakService = sakService,
            personService = mock {
                on { hentPerson(any(), any()) } doReturn
                    person(fnr = fnr).right()
            },
            repository = mock {
                on { lagre(any(), any()) } doReturn true
                on { oppdaterJournalpostId(any(), any()) } doReturn true
            },

            pdfByggerKlient = mock {
                on { lagPdf(any<PdfBestilling>()) } doReturn pdf.right()
            },

            forstesideGeneratorService = mock {
                on { genererForKontrollnotat(any()) } doReturn forstesideResponse.right()
            },
            clock = fixedClock,
            journalførKontrollnotatClient = mock {
                on { journalførKontrollnotat(any()) } doReturn
                    journalpostId.right()
            },
            oppgaveService = oppgaveService,
            utbetalingService = mock {
                on { hentUtbetalingerForSakId(sakId) } doReturn utbetalingerStans(sakId = sakId)
            },
        )
        service.lagre(
            sakId = sakId,
            kontrollsamtaleNotat = kontrollsamtaleNotat,
        ) shouldBe kontrollsamtaleNotat.right()
    }

    companion object {
        @JvmStatic
        fun utbetalingstilfeller(): List<Arguments> {
            val iDag = LocalDate.now(fixedClock)
            val periode = Periode.create(
                fraOgMed = iDag.withDayOfMonth(1),
                tilOgMed = år(iDag.plusYears(1).year).tilOgMed,
            )
            val stansNesteMåned = iDag.plusMonths(1).withDayOfMonth(1)
            return listOf(
                Arguments.of(utbetalingerStans(nyPeriode = periode), 1),
                Arguments.of(utbetalingerStans(nyPeriode = periode, stansFraOgMed = stansNesteMåned), 1),
                Arguments.of(utbetalingerNy(periode = periode), 0),
                Arguments.of(utbetalingerReaktivering(nyPeriode = periode), 0),
                Arguments.of(
                    utbetalingerReaktivering(
                        nyPeriode = periode,
                        stansFraOgMed = stansNesteMåned,
                        reaktiveringFraOgMed = stansNesteMåned,
                    ),
                    0,
                ),
                Arguments.of(utbetalingerOpphør(nyPeriode = periode), 0),
                Arguments.of(Utbetalinger(), 0),
            )
        }
    }
}
