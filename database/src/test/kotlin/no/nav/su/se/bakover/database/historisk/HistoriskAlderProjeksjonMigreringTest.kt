package no.nav.su.se.bakover.database.historisk

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import no.nav.su.se.bakover.common.infrastructure.persistence.Flyway
import no.nav.su.se.bakover.common.infrastructure.persistence.insert
import no.nav.su.se.bakover.common.infrastructure.persistence.oppdatering
import no.nav.su.se.bakover.domain.historisk.InfotrygdTabeller
import no.nav.su.se.bakover.domain.historisk.NyHistoriskTabellimport
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskAlderProjeksjonStatus
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskVedtakId
import no.nav.su.se.bakover.test.persistence.TestDataHelper
import no.nav.su.se.bakover.test.persistence.migratedDb
import org.flywaydb.core.api.FlywayException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

internal class HistoriskAlderProjeksjonMigreringTest {
    @Test
    fun `krever manuell opprydding og beholder gjenværende projeksjon og alle råimporter`() {
        val dataSource = migratedDb(version = 315)
        val helper = TestDataHelper(dataSource)
        val importRepo = HistoriskImportPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        fun opprettImport() = importRepo.opprettImport(
            listOf(NyHistoriskTabellimport(InfotrygdTabeller.T_STONAD, 0, listOf("STONAD_ID"))),
        ).also { importRepo.fullførImport(it.id) }

        val importSomBeholdes = opprettImport()
        val annenImport = opprettImport()
        val personident = "12345678910"
        val stønadId = "1"
        val vedtakId = HistoriskVedtakId(2)
        val sats = BigDecimal("1500")
        val projeksjonSomBeholdes = UUID.randomUUID()
        val projeksjoner = mapOf(importSomBeholdes.id to projeksjonSomBeholdes, annenImport.id to UUID.randomUUID())
        val fullført = Instant.parse("2026-01-01T00:00:00Z")
        helper.sessionFactory.withTransaction { tx ->
            projeksjoner.forEach { (importId, projeksjonId) ->
                """
                INSERT INTO historisk_alder_projeksjon (id, import_id, status, fullført)
                VALUES (:id, :import_id, :status, :fullfort)
                """.trimIndent().insert(
                    mapOf(
                        "id" to projeksjonId,
                        "import_id" to importId,
                        "status" to HistoriskAlderProjeksjonStatus.FULLFØRT.name,
                        "fullfort" to fullført,
                    ),
                    tx,
                )
            }
            """
            INSERT INTO historisk_alder_stonad (projeksjon_id, import_id, stonad_id, person_lopenummer, personident)
            VALUES (:projeksjon_id, :import_id, :stonad_id, '1', :personident)
            """.trimIndent().insert(
                mapOf(
                    "projeksjon_id" to projeksjonSomBeholdes,
                    "import_id" to importSomBeholdes.id,
                    "stonad_id" to stønadId,
                    "personident" to personident,
                ),
                tx,
            )
            """
            INSERT INTO historisk_alder_vedtak (projeksjon_id, import_id, vedtak_id, stonad_id, sakstype_raw, resultat_raw)
            VALUES (:projeksjon_id, :import_id, :vedtak_id, :stonad_id, '1', 'I')
            """.trimIndent().insert(
                mapOf(
                    "projeksjon_id" to projeksjonSomBeholdes,
                    "import_id" to importSomBeholdes.id,
                    "vedtak_id" to vedtakId.value.toString(),
                    "stonad_id" to stønadId,
                ),
                tx,
            )
            """
            INSERT INTO historisk_alder_manedsbelop (projeksjon_id, import_id, vedtak_id, sats, fradrag)
            VALUES (:projeksjon_id, :import_id, :vedtak_id, :sats, 0)
            """.trimIndent().insert(
                mapOf(
                    "projeksjon_id" to projeksjonSomBeholdes,
                    "import_id" to importSomBeholdes.id,
                    "vedtak_id" to vedtakId.value.toString(),
                    "sats" to sats,
                ),
                tx,
            )
        }

        val flyway = Flyway(dataSource, "postgres")
        assertThrows<FlywayException> { flyway.migrate() }.message.orEmpty() shouldContain
            "Rydd opp i historiske aldersprojeksjoner manuelt før migrering"

        helper.sessionFactory.withTransaction { tx ->
            """
            DELETE FROM historisk_alder_projeksjon
            WHERE import_id = :import_id
            """.trimIndent().oppdatering(
                mapOf("import_id" to annenImport.id),
                tx,
            )
        } shouldBe 1

        flyway.migrate()

        val repo = HistoriskAlderProjeksjonPostgresRepo(helper.sessionFactory, helper.dbMetrics)
        repo.hentProjeksjon(importSomBeholdes.id)?.status shouldBe HistoriskAlderProjeksjonStatus.FULLFØRT
        repo.hentProjeksjon(annenImport.id) shouldBe null
        repo.hentVedtaksperioder(personident).single().vedtakId shouldBe vedtakId
        repo.hentMånedsbeløpForVedtak(vedtakId).månedsbeløp.single().sats shouldBe sats
        importRepo.hentAlleImporter().map { it.id }.toSet() shouldBe setOf(importSomBeholdes.id, annenImport.id)
    }
}
