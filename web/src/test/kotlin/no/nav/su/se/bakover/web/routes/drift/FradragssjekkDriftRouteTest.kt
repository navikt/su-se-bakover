package no.nav.su.se.bakover.web.routes.drift

import io.kotest.matchers.shouldBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.su.se.bakover.common.brukerrolle.Brukerrolle
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.web.TestServicesBuilder
import no.nav.su.se.bakover.web.defaultRequest
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragsjobbenService
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkDriftResultat
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkDriftoversikt
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkFradragStatistikk
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkKjøringStatus
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOppgaverForMåned
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOpprettetOppgave
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOppsummering
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkSakStatus
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkSakstypeStatistikk
import no.nav.su.se.bakover.web.testSusebakoverWithMockedDb
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import vilkår.inntekt.domain.grunnlag.Fradragstype
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal class FradragssjekkDriftRouteTest {

    @Test
    fun `returnerer siste kjøring og oppgaver for inneværende måned hver for seg`() {
        val fradragstype = Fradragstype.Kategori.Alderspensjon.name
        val forventetResultat = FradragssjekkDriftResultat(
            id = UUID.fromString("11111111-1111-1111-1111-111111111111"),
            dato = LocalDate.parse("2026-09-01"),
            dryRun = false,
            status = FradragssjekkKjøringStatus.FULLFØRT,
            opprettet = Instant.parse("2026-09-01T06:00:00Z"),
            ferdigstilt = Instant.parse("2026-09-01T06:05:00Z"),
            oppsummering = FradragssjekkOppsummering(
                nøkkeltall = mapOf(FradragssjekkSakStatus.OPPGAVE_OPPRETTET to 1),
                antallOppgaver = 1,
                oppgaverPerSakstype = listOf(
                    FradragssjekkSakstypeStatistikk(
                        sakstype = Sakstype.ALDER,
                        antallOppgaver = 1,
                        oppgaverPerFradrag = listOf(
                            FradragssjekkFradragStatistikk(
                                fradragstype = fradragstype,
                                beskrivelse = null,
                                antallOppgaver = 1,
                            ),
                        ),
                    ),
                ),
            ),
            opprettedeOppgaver = listOf(
                FradragssjekkOpprettetOppgave(
                    sakId = UUID.fromString("22222222-2222-2222-2222-222222222222"),
                    saksnummer = Saksnummer(2026001),
                    oppgaveId = OppgaveId("12345"),
                    fradragstyper = listOf(fradragstype),
                ),
            ),
        )
        val forventetOversikt = FradragssjekkDriftoversikt(
            sisteKjøring = forventetResultat,
            oppgaverForMåned = FradragssjekkOppgaverForMåned(
                månedFraOgMed = forventetResultat.dato.plusMonths(1),
                opprettedeOppgaver = emptyList(),
            ),
        )
        val fradragsjobbenService = mock<FradragsjobbenService> {
            on { hentDriftoversikt() } doReturn forventetOversikt
        }

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(fradragsjobbenService = fradragsjobbenService),
                )
            }
            defaultRequest(
                HttpMethod.Get,
                "$DRIFT_PATH/fradragssjekk/resultat",
                listOf(Brukerrolle.Drift),
            ) {}.apply {
                status shouldBe HttpStatusCode.OK
                deserialize<FradragssjekkDriftoversikt>(bodyAsText()) shouldBe forventetOversikt
            }
        }
    }

    @Test
    fun `returnerer oppgaver for måneden selv når ingen kjøring er registrert`() {
        val oversikt = FradragssjekkDriftoversikt(
            sisteKjøring = null,
            oppgaverForMåned = FradragssjekkOppgaverForMåned(
                månedFraOgMed = februar(2026).fraOgMed,
                opprettedeOppgaver = listOf(
                    FradragssjekkOpprettetOppgave(
                        sakId = UUID.fromString("22222222-2222-2222-2222-222222222222"),
                        saksnummer = Saksnummer(2026001),
                        oppgaveId = OppgaveId("12345"),
                        fradragstyper = listOf(Fradragstype.Kategori.Alderspensjon.name),
                    ),
                ),
            ),
        )
        val fradragsjobbenService = mock<FradragsjobbenService> {
            on { hentDriftoversikt() } doReturn oversikt
        }

        testApplication {
            application {
                testSusebakoverWithMockedDb(
                    services = TestServicesBuilder.services(fradragsjobbenService = fradragsjobbenService),
                )
            }
            defaultRequest(
                HttpMethod.Get,
                "$DRIFT_PATH/fradragssjekk/resultat",
                listOf(Brukerrolle.Drift),
            ) {}.apply {
                status shouldBe HttpStatusCode.OK
                deserialize<FradragssjekkDriftoversikt>(bodyAsText()) shouldBe oversikt
            }
        }
    }
}
