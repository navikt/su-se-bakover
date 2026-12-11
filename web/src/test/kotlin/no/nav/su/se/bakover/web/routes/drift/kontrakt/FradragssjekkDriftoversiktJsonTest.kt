package no.nav.su.se.bakover.web.routes.drift.kontrakt

import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.web.Frontendkontrakt
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkDriftResultat
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkDriftoversikt
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkKjøringStatus
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOppgaverForMåned
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOpprettetOppgave
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkOppsummering
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragssjekkSakStatus
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import vilkår.inntekt.domain.grunnlag.Fradragstype
import java.time.Instant
import java.util.UUID

@Frontendkontrakt
internal class FradragssjekkDriftoversiktJsonTest {

    @Test
    fun `serialiserer siste kjøring og månedsoppgaver i separate felt`() {
        val måned = februar(2026)
        val oversikt = FradragssjekkDriftoversikt(
            sisteKjøring = FradragssjekkDriftResultat(
                id = UUID.fromString("11111111-1111-1111-1111-111111111111"),
                dato = måned.minusMonths(1).fraOgMed,
                dryRun = false,
                status = FradragssjekkKjøringStatus.FULLFØRT,
                opprettet = Instant.parse("2026-01-01T06:00:00Z"),
                ferdigstilt = Instant.parse("2026-01-01T06:05:00Z"),
                oppsummering = FradragssjekkOppsummering(
                    nøkkeltall = mapOf(FradragssjekkSakStatus.INGEN_AVVIK to 1),
                    antallOppgaver = 0,
                    oppgaverPerSakstype = emptyList(),
                ),
                opprettedeOppgaver = emptyList(),
            ),
            oppgaverForMåned = FradragssjekkOppgaverForMåned(
                månedFraOgMed = måned.fraOgMed,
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

        JSONAssert.assertEquals(
            """
            {
                "sisteKjøring": {
                    "id": "11111111-1111-1111-1111-111111111111",
                    "dato": "2026-01-01",
                    "dryRun": false,
                    "status": "FULLFØRT",
                    "opprettet": "2026-01-01T06:00:00Z",
                    "ferdigstilt": "2026-01-01T06:05:00Z",
                    "oppsummering": {
                        "nøkkeltall": {"INGEN_AVVIK": 1},
                        "antallOppgaver": 0,
                        "oppgaverPerSakstype": []
                    },
                    "opprettedeOppgaver": [],
                    "feilmelding": null
                },
                "oppgaverForMåned": {
                    "månedFraOgMed": "2026-02-01",
                    "opprettedeOppgaver": [
                        {
                            "sakId": "22222222-2222-2222-2222-222222222222",
                            "saksnummer": 2026001,
                            "oppgaveId": "12345",
                            "fradragstyper": ["Alderspensjon"]
                        }
                    ]
                }
            }
            """.trimIndent(),
            serialize(oversikt),
            JSONCompareMode.STRICT,
        )
    }
}
