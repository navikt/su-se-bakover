package no.nav.su.se.bakover.database.historisk

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotliquery.Row
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.infrastructure.persistence.DbMetrics
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionContext.Companion.withSession
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionFactory
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresTransactionContext.Companion.withTransaction
import no.nav.su.se.bakover.common.infrastructure.persistence.Session
import no.nav.su.se.bakover.common.infrastructure.persistence.hent
import no.nav.su.se.bakover.common.infrastructure.persistence.hentListe
import no.nav.su.se.bakover.common.infrastructure.persistence.insert
import no.nav.su.se.bakover.common.infrastructure.persistence.oppdatering
import no.nav.su.se.bakover.common.infrastructure.persistence.tidspunkt
import no.nav.su.se.bakover.common.infrastructure.persistence.uuid30
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdAttestering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregning
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingRepo
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingStatus
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtak
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksbrevvalg
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksoppsummering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskeVedtakSomRevurderesMånedsvis
import no.nav.su.se.bakover.domain.historisk.revurdering.IverksatteMånedsresultater
import no.nav.su.se.bakover.domain.historisk.revurdering.KunneIkkeOppretteHistoriskInfotrygdRevurdering
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdSimulering
import no.nav.su.se.bakover.hendelse.domain.DefaultHendelseMetadata
import no.nav.su.se.bakover.hendelse.domain.Hendelse
import no.nav.su.se.bakover.hendelse.domain.HendelseId
import no.nav.su.se.bakover.hendelse.domain.Hendelsestype
import no.nav.su.se.bakover.hendelse.domain.Hendelsesversjon
import no.nav.su.se.bakover.hendelse.infrastructure.persistence.HendelsePostgresRepo
import no.nav.su.se.bakover.hendelse.infrastructure.persistence.toDbJson
import org.slf4j.LoggerFactory
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.utbetaling.Utbetalinger
import java.time.YearMonth
import java.util.UUID

private val opphørsmeldingstype = Hendelsestype("HISTORISK_INFOTRYGD_OPPHØRSMELDING")
private const val KVITTERINGSTYPE = "KNYTTET_UTBETALINGSKVITTERING_TIL_SAK"

class HistoriskInfotrygdRevurderingPostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
    private val dbMetrics: DbMetrics,
) : HistoriskInfotrygdRevurderingRepo {
    private val hendelseRepo = HendelsePostgresRepo(sessionFactory, dbMetrics)
    private val log = LoggerFactory.getLogger(this::class.java)

    // Brukes bare ved lokal oppstart.
    fun nullstillForLokalSeed(): Boolean =
        dbMetrics.timeQuery("nullstillHistoriskInfotrygdForLokalSeed") {
            sessionFactory.withTransaction { tx ->
                val harOrdinærUtbetaling = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM historisk_infotrygd_revurderingsvedtak v
                        JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
                        JOIN utbetaling u ON u.sakId = r.sak_id
                        WHERE NOT EXISTS (
                            SELECT 1 FROM historisk_infotrygd_revurderingsvedtak
                            WHERE utbetaling_id = u.id
                        )
                    ) AS har_ordinær_utbetaling
                """.trimIndent().hent(emptyMap(), tx) { it.boolean("har_ordinær_utbetaling") }
                if (harOrdinærUtbetaling != false) {
                    log.warn("Hopper over lokal nullstilling av Infotrygd-testdata for å bevare ordinære utbetalinger.")
                    return@withTransaction false
                }

                """
                    WITH historiske_utbetalinger AS (
                        SELECT v.id, v.utbetaling_id, r.sak_id
                        FROM historisk_infotrygd_revurderingsvedtak v
                        JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
                    ), sakskvitteringer AS (
                        SELECT h.hendelseId, h.tidligereHendelseId
                        FROM hendelse h
                        JOIN historiske_utbetalinger u ON u.sak_id = h.sakId AND u.utbetaling_id = h.data ->> 'utbetalingId'
                        WHERE h.type = :kvitteringstype
                    ), slettede_hendelser AS (
                        DELETE FROM hendelse h
                        WHERE h.hendelseId IN (SELECT hendelseId FROM sakskvitteringer)
                           OR (h.type = :ra_kvitteringstype AND (
                               h.hendelseId IN (SELECT tidligereHendelseId FROM sakskvitteringer)
                               OR EXISTS (
                                   SELECT 1 FROM historiske_utbetalinger u
                                   WHERE strpos(h.data ->> 'originalKvittering', '<henvisning>' || u.utbetaling_id || '</henvisning>') > 0
                               )
                           ))
                           OR (h.type = :meldingstype AND h.entitetId IN (SELECT id FROM historiske_utbetalinger))
                        RETURNING h.hendelseId
                    )
                    DELETE FROM hendelse_konsument
                    WHERE hendelseId IN (SELECT hendelseId FROM slettede_hendelser)
                """.trimIndent().oppdatering(
                    mapOf(
                        "kvitteringstype" to KVITTERINGSTYPE,
                        "ra_kvitteringstype" to "MOTTATT_UTBETALINGSKVITTERING",
                        "meldingstype" to opphørsmeldingstype.toString(),
                    ),
                    tx,
                )
                """
                    DELETE FROM dokument_distribusjon
                    WHERE dokumentId IN (SELECT id FROM dokument WHERE historisk_revurdering_id IS NOT NULL)
                """.trimIndent().oppdatering(emptyMap(), tx)
                "DELETE FROM dokument WHERE historisk_revurdering_id IS NOT NULL".oppdatering(emptyMap(), tx)
                "DELETE FROM mottaker WHERE referanse_type = 'HISTORISK_INFOTRYGD_REVURDERING'".oppdatering(emptyMap(), tx)
                """
                    DELETE FROM utbetaling u
                    USING historisk_infotrygd_revurderingsvedtak v
                    WHERE u.id = v.utbetaling_id
                """.trimIndent().oppdatering(emptyMap(), tx)
                """
                    DELETE FROM historisk_infotrygd_revurderingsvedtak
                    WHERE revurdering_id IN (SELECT id FROM historisk_infotrygd_revurdering)
                """.trimIndent().oppdatering(emptyMap(), tx)
                "DELETE FROM historisk_infotrygd_revurdering WHERE id IS NOT NULL".oppdatering(emptyMap(), tx)
                "DELETE FROM historisk_alder_projeksjon WHERE import_id IS NOT NULL".oppdatering(emptyMap(), tx)
                "DELETE FROM historisk_import WHERE id IS NOT NULL".oppdatering(emptyMap(), tx)
                true
            }
        }

    fun hentUkvitterteOpphørsmeldingerForLokalKvittering(): List<String> =
        sessionFactory.withSession { session ->
            """
                SELECT melding.data ->> 'melding' AS melding
                FROM historisk_infotrygd_revurderingsvedtak v
                JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
                JOIN hendelse melding ON melding.entitetId = v.id AND melding.type = :meldingstype
                WHERE NOT EXISTS (
                    SELECT 1 FROM hendelse kvittering
                    WHERE kvittering.sakId = r.sak_id
                      AND kvittering.type = :kvitteringstype
                      AND kvittering.data ->> 'utbetalingId' = v.utbetaling_id
                )
                ORDER BY v.iverksatt, v.id
            """.trimIndent().hentListe(
                mapOf(
                    "meldingstype" to opphørsmeldingstype.toString(),
                    "kvitteringstype" to KVITTERINGSTYPE,
                ),
                session,
            ) { it.string("melding") }
        }

    override fun opprett(
        revurdering: HistoriskInfotrygdRevurdering,
        projeksjonFullført: Tidspunkt,
    ): Either<KunneIkkeOppretteHistoriskInfotrygdRevurdering, HistoriskInfotrygdRevurdering> =
        dbMetrics.timeQuery("opprettHistoriskInfotrygdRevurdering") {
            sessionFactory.withTransaction { tx ->
                låsSak(revurdering.sakId, tx)
                val fullført = """
                    SELECT fullført
                    FROM historisk_alder_projeksjon
                    WHERE import_id = :import_id AND status = 'FULLFØRT'
                    FOR KEY SHARE
                """.trimIndent().hent(mapOf("import_id" to revurdering.importId), tx) { it.tidspunkt("fullført") }
                if (fullført != projeksjonFullført) {
                    return@withTransaction KunneIkkeOppretteHistoriskInfotrygdRevurdering.ProjeksjonEndret.left()
                }
                finnFørsteMånedMedIverksattHistoriskVedtak(revurdering, tx)?.let { måned ->
                    return@withTransaction KunneIkkeOppretteHistoriskInfotrygdRevurdering
                        .OverlapperIverksattHistoriskVedtak(måned).left()
                }
                finnOverlappendeÅpenBehandling(revurdering, tx)?.let { eksisterende ->
                    return@withTransaction KunneIkkeOppretteHistoriskInfotrygdRevurdering
                        .OverlapperÅpenBehandling(
                            eksisterendeRevurderingId = eksisterende.id,
                            sakId = eksisterende.sakId,
                        )
                        .left()
                }
                lagreNyBehandling(revurdering, tx)
                revurdering.right()
            }
        }

    override fun lagre(
        revurdering: HistoriskInfotrygdRevurdering,
        transactionContext: TransactionContext,
    ) {
        dbMetrics.timeQuery("lagreHistoriskInfotrygdRevurdering") {
            transactionContext.withTransaction { tx ->
                val antallOppdatert = """
                UPDATE historisk_infotrygd_revurdering
                SET status = :status,
                    saksbehandler = :saksbehandler,
                    oppdatert = :oppdatert,
                    begrunnelse = CASE WHEN :status = 'AVSLUTTET' THEN :avslutningsbegrunnelse ELSE begrunnelse END,
                    vedtaksbrevvalg = :vedtaksbrevvalg,
                    vedtaksbrev_fritekst = :vedtaksbrev_fritekst,
                    forhandsvarsel = CAST(:forhandsvarsel AS JSONB),
                    beregning = CAST(:historisk_beregning_json AS JSONB),
                    attesteringer = CAST(:attesteringer AS JSONB),
                    simulering = CAST(:simulering AS JSONB)
                WHERE id = :id AND status <> :iverksatt_status
                """.trimIndent().oppdatering(
                    mapOf(
                        "id" to revurdering.id.value,
                        "status" to revurdering.status.name,
                        "iverksatt_status" to HistoriskInfotrygdRevurderingStatus.IVERKSATT.name,
                        "saksbehandler" to revurdering.saksbehandler.navIdent,
                        "oppdatert" to revurdering.oppdatert,
                        "avslutningsbegrunnelse" to revurdering.avslutningsbegrunnelse,
                        "vedtaksbrevvalg" to revurdering.vedtaksbrevvalg.tilDbverdi(),
                        "vedtaksbrev_fritekst" to revurdering.vedtaksbrevFritekst,
                        "forhandsvarsel" to revurdering.forhåndsvarsel.serializeForhåndsvarsel(),
                        "historisk_beregning_json" to revurdering.beregning?.let {
                            HistoriskInfotrygdBeregningDbJson.fromDomain(it).serialize()
                        },
                        "attesteringer" to revurdering.attesteringer.serializeAttesteringer(),
                        "simulering" to revurdering.simulering.serializeHistoriskSimulering(),
                    ),
                    tx,
                )
                check(antallOppdatert == 1) { "Fant ingen historisk revurdering som kunne oppdateres" }
            }
        }
    }

    override fun hent(id: HistoriskInfotrygdRevurderingId): HistoriskInfotrygdRevurdering? =
        dbMetrics.timeQuery("hentHistoriskInfotrygdRevurdering") {
            sessionFactory.withSession { session ->
                val behandling = """
                    SELECT *
                    FROM historisk_infotrygd_revurdering
                    WHERE id = :id
                """.trimIndent().hent(mapOf("id" to id.value), session) { it.tilBehandlingRad() }
                    ?: return@withSession null

                behandling.toDomain()
            }
        }

    override fun hentForSak(sakId: UUID): List<HistoriskInfotrygdRevurderingOversiktsrad> =
        dbMetrics.timeQuery("hentHistoriskeInfotrygdRevurderingerForSak") {
            sessionFactory.withSession { session ->
                """
                    SELECT r.id, r.sak_id, r.fra_og_med, r.til_og_med, r.status, r.saksbehandler,
                           r.begrunnelse, r.opprettet, r.oppdatert, v.id AS vedtak_id, v.iverksatt,
                           v.beregning #>> '{månedsresultater,0,type}' AS beregningsutfall
                    FROM historisk_infotrygd_revurdering r
                    LEFT JOIN historisk_infotrygd_revurderingsvedtak v ON v.revurdering_id = r.id
                    WHERE r.sak_id = :sak_id
                    ORDER BY r.opprettet DESC, r.id
                """.trimIndent().hentListe(
                    mapOf("sak_id" to sakId),
                    session,
                ) { row ->
                    val status = HistoriskInfotrygdRevurderingStatus.valueOf(row.string("status"))
                    HistoriskInfotrygdRevurderingOversiktsrad(
                        id = HistoriskInfotrygdRevurderingId(row.uuid("id")),
                        sakId = row.uuid("sak_id"),
                        periode = Periode.create(row.localDate("fra_og_med"), row.localDate("til_og_med")),
                        status = status,
                        saksbehandler = NavIdentBruker.Saksbehandler(row.string("saksbehandler")),
                        avslutningsbegrunnelse = row.stringOrNull("begrunnelse")
                            .takeIf { status == HistoriskInfotrygdRevurderingStatus.AVSLUTTET },
                        opprettet = row.tidspunkt("opprettet"),
                        oppdatert = row.tidspunkt("oppdatert"),
                        vedtak = row.uuidOrNull("vedtak_id")?.let { vedtakId ->
                            HistoriskInfotrygdRevurderingOversiktsrad.Vedtaksreferanse(
                                id = HistoriskInfotrygdRevurderingsvedtakId(vedtakId),
                                iverksatt = row.tidspunkt("iverksatt"),
                                beregningsutfall = HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
                                    .valueOf(row.string("beregningsutfall")),
                            )
                        },
                    )
                }
            }
        }

    override fun låsSakForIverksettelse(sakId: UUID, transaksjon: TransactionContext) {
        transaksjon.withTransaction { tx -> låsSak(sakId, tx) }
    }

    override fun hentVedtaksoppsummering(id: HistoriskInfotrygdRevurderingsvedtakId): HistoriskInfotrygdVedtaksoppsummering? =
        dbMetrics.timeQuery("hentHistoriskInfotrygdVedtaksoppsummering") {
            sessionFactory.withSession { session ->
                """
                    SELECT v.revurdering_id, v.iverksatt, v.attestant, v.beregning,
                           r.sak_id, r.saksbehandler, r.attesteringer
                    FROM historisk_infotrygd_revurderingsvedtak v
                    JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
                    WHERE v.id = :id
                """.trimIndent().hent(mapOf("id" to id.value), session) { row ->
                    val attestant = NavIdentBruker.Attestant(row.string("attestant"))
                    val attestering = row.string("attesteringer").deserializeAttesteringer().lastOrNull()
                    check(attestering is HistoriskInfotrygdAttestering.Godkjent && attestering.attestant == attestant) {
                        "Historisk vedtak mangler en godkjent attestering fra vedtakets attestant"
                    }
                    HistoriskInfotrygdVedtaksoppsummering(
                        id = id,
                        revurderingId = HistoriskInfotrygdRevurderingId(row.uuid("revurdering_id")),
                        sakId = row.uuid("sak_id"),
                        iverksatt = row.tidspunkt("iverksatt"),
                        saksbehandler = NavIdentBruker.Saksbehandler(row.string("saksbehandler")),
                        attestering = attestering,
                        måneder = deserialize<HistoriskInfotrygdBeregningDbJson>(row.string("beregning"))
                            .tilVedtaksoppsummering(),
                    )
                }
            }
        }

    override fun lagreIverksettelse(
        iverksatt: HistoriskInfotrygdRevurdering,
        forventetStatus: HistoriskInfotrygdRevurderingStatus,
        forventetOppdatert: Tidspunkt,
        transaksjon: TransactionContext,
    ): Boolean = transaksjon.withTransaction { tx ->
        check(iverksatt.status == HistoriskInfotrygdRevurderingStatus.IVERKSATT)
        """
        UPDATE historisk_infotrygd_revurdering
        SET status = :status, oppdatert = :oppdatert, attesteringer = CAST(:attesteringer AS JSONB)
        WHERE id = :id AND sak_id = :sak_id AND status = :forventet_status AND oppdatert = :forventet_oppdatert
        """.trimIndent().oppdatering(
            mapOf(
                "id" to iverksatt.id.value,
                "sak_id" to iverksatt.sakId,
                "status" to iverksatt.status.name,
                "oppdatert" to iverksatt.oppdatert,
                "attesteringer" to iverksatt.attesteringer.serializeAttesteringer(),
                "forventet_status" to forventetStatus.name,
                "forventet_oppdatert" to forventetOppdatert,
            ),
            tx,
        ) == 1
    }

    override fun finnesUtbetalingForSak(sakId: UUID, transaksjon: TransactionContext): Boolean =
        transaksjon.withTransaction { tx ->
            "SELECT 1 FROM utbetaling WHERE sakId = :sak_id LIMIT 1"
                .hent(mapOf("sak_id" to sakId), tx) { true } ?: false
        }

    override fun finnesOpphørsmeldingForSak(sakId: UUID, transaksjon: TransactionContext?): Boolean =
        (transaksjon ?: sessionFactory.newSessionContext()).withSession { session ->
            """
            SELECT 1 FROM historisk_infotrygd_revurderingsvedtak v
            JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
            JOIN hendelse h ON h.entitetId = v.id AND h.type = :type
            WHERE r.sak_id = :sak_id
            LIMIT 1
            """.trimIndent().hent(mapOf("sak_id" to sakId, "type" to opphørsmeldingstype.toString()), session) { true } ?: false
        }

    // Rent opphør oppretter ingen rad i utbetaling, men neste ordinære simulering trenger en forgjengerlinje.
    // historisk_infotrygd_revurdering gir sakens ID, og historisk_infotrygd_revurderingsvedtak gir utbetalings-ID-en.
    // Utbetalings-ID-en er en UUID30 som normalt ligger i utbetaling.id. Ved rent opphør lagres den
    // som data.utbetalingId på både opphørsmeldingen og sakskvitteringen. Den er ikke hendelsens egen ID.
    // Beregningen avgjør om det er rent opphør. Først når siste kvittering er godkjent, leser vi
    // linje-ID-en fra sendt XML i opphørsmeldingen som peker på vedtaket.
    override fun hentSisteOpphørslinjeMedOkKvittering(sakId: UUID): Either<Utbetalinger.Kvitteringsfeil, UUID30?> =
        sessionFactory.withSession { session ->
            val vedtak = hentIverksatteOpphørsvedtak(sakId, session).firstOrNull()
                ?: return@withSession null.right()
            when (hentSisteKvitteringsstatus(sakId, vedtak.utbetalingId, session)) {
                Kvittering.Utbetalingsstatus.OK, Kvittering.Utbetalingsstatus.OK_MED_VARSEL -> {
                    val linjeId = hentSisteLinjeFraOpphørsmelding(vedtak.id, session)
                        ?: throw IllegalStateException("Iverksatt historisk opphør med godkjent kvittering mangler opphørsmelding.")
                    linjeId.right()
                }

                Kvittering.Utbetalingsstatus.FEIL -> Utbetalinger.Kvitteringsfeil.Feilkvittering.left()
                null -> Utbetalinger.Kvitteringsfeil.AvventerKvittering.left()
            }
        }

    private fun hentIverksatteOpphørsvedtak(sakId: UUID, session: Session): List<IverksattOpphørsvedtak> =
        """
        SELECT v.id, v.utbetaling_id, v.beregning
        FROM historisk_infotrygd_revurderingsvedtak v
        JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
        WHERE r.sak_id = :sak_id
        ORDER BY v.iverksatt DESC, v.id DESC
        """.trimIndent().hentListe(mapOf("sak_id" to sakId), session) { row ->
            val beregning = HistoriskInfotrygdBeregningDbJson.deserialize(row.string("beregning"))
            if (beregning.erOpphør) IverksattOpphørsvedtak(row.uuid("id"), row.uuid30("utbetaling_id")) else null
        }.filterNotNull()

    private fun hentSisteKvitteringsstatus(
        sakId: UUID,
        utbetalingId: UUID30,
        session: Session,
    ): Kvittering.Utbetalingsstatus? =
        """
        SELECT data ->> 'utbetalingsstatus' AS status
        FROM hendelse
        WHERE sakId = :sak_id AND type = :kvitteringstype
          AND data ->> 'utbetalingId' = :utbetaling_id
        ORDER BY versjon DESC
        LIMIT 1
        """.trimIndent().hent(
            mapOf(
                "sak_id" to sakId,
                "kvitteringstype" to KVITTERINGSTYPE,
                "utbetaling_id" to utbetalingId.toString(),
            ),
            session,
        ) { Kvittering.Utbetalingsstatus.valueOf(it.string("status")) }

    private fun hentSisteLinjeFraOpphørsmelding(vedtakId: UUID, session: Session): UUID30? =
        """
        SELECT CAST((xpath(
            '(/Oppdrag/oppdrag-110/oppdrags-linje-150)[last()]/delytelseId/text()',
            CAST(data ->> 'melding' AS xml)
        ))[1] AS text) AS siste_linje
        FROM hendelse
        WHERE entitetId = :vedtak_id AND type = :meldingstype
        """.trimIndent().hent(
            mapOf("vedtak_id" to vedtakId, "meldingstype" to opphørsmeldingstype.toString()),
            session,
        ) { row ->
            UUID30.fromString(checkNotNull(row.stringOrNull("siste_linje")) { "Historisk opphør mangler linje-ID" })
        }

    private data class IverksattOpphørsvedtak(val id: UUID, val utbetalingId: UUID30)

    override fun finnesOpphørsmelding(sakId: UUID, utbetalingId: UUID30): Boolean =
        sessionFactory.withSession { session ->
            """
            SELECT 1 FROM historisk_infotrygd_revurderingsvedtak v
            JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
            JOIN hendelse h ON h.entitetId = v.id AND h.type = :type
            WHERE r.sak_id = :sak_id AND v.utbetaling_id = :utbetaling_id
            """.trimIndent().hent(
                mapOf("sak_id" to sakId, "utbetaling_id" to utbetalingId, "type" to opphørsmeldingstype.toString()),
                session,
            ) { true } ?: false
        }

    override fun hentLåstForUtbetaling(
        utbetalingId: UUID30,
        transaksjon: TransactionContext,
    ): HistoriskInfotrygdRevurdering? = transaksjon.withTransaction { tx ->
        """
        SELECT r.* FROM historisk_infotrygd_revurderingsvedtak v
        JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
        WHERE v.utbetaling_id = :utbetaling_id
        FOR UPDATE OF r
        """.trimIndent().hent(mapOf("utbetaling_id" to utbetalingId), tx) { it.tilBehandlingRad().toDomain() }
    }

    override fun finnesVedtaksbrev(id: HistoriskInfotrygdRevurderingId, transaksjon: TransactionContext): Boolean =
        transaksjon.withTransaction { tx ->
            "SELECT 1 FROM dokument WHERE historisk_revurdering_id = :id AND type = 'VEDTAK' AND NOT er_kopi LIMIT 1"
                .hent(mapOf("id" to id.value), tx) { true } ?: false
        }

    override fun lagreVedtak(
        vedtak: HistoriskInfotrygdRevurderingsvedtak,
        transactionContext: TransactionContext,
    ) {
        dbMetrics.timeQuery("lagreHistoriskInfotrygdRevurderingsvedtak") {
            transactionContext.withTransaction { tx ->
                """
                    INSERT INTO historisk_infotrygd_revurderingsvedtak (
                        id, revurdering_id, utbetaling_id, iverksatt, attestant, beregning
                    ) VALUES (
                        :id, :revurdering_id, :utbetaling_id, :iverksatt, :attestant,
                        CAST(:historisk_beregning_json AS JSONB)
                    )
                """.trimIndent().insert(
                    mapOf(
                        "id" to vedtak.id.value,
                        "revurdering_id" to vedtak.revurderingId.value,
                        "utbetaling_id" to vedtak.utbetalingId,
                        "iverksatt" to vedtak.iverksatt,
                        "attestant" to vedtak.attestant.navIdent,
                        "historisk_beregning_json" to
                            HistoriskInfotrygdBeregningDbJson.fromDomain(vedtak.beregning).serialize(),
                    ),
                    tx,
                )
                vedtak.opphørsmelding?.let {
                    hendelseRepo.persisterHendelse(
                        hendelse = OpphørsmeldingHendelse(vedtak.id.value, vedtak.iverksatt),
                        type = opphørsmeldingstype,
                        data = serialize(OpphørsmeldingData(vedtak.utbetalingId.toString(), it.value)),
                        sessionContext = transactionContext,
                        meta = DefaultHendelseMetadata.tom().toDbJson(),
                    )
                }
            }
        }
    }

    private data class OpphørsmeldingData(val utbetalingId: String, val melding: String)

    private class OpphørsmeldingHendelse(
        override val entitetId: UUID,
        override val hendelsestidspunkt: Tidspunkt,
    ) : Hendelse<OpphørsmeldingHendelse> {
        override val hendelseId = HendelseId.generer()
        override val tidligereHendelseId: HendelseId? = null
        override val versjon = Hendelsesversjon(1)

        override fun compareTo(other: OpphørsmeldingHendelse): Int =
            compareValuesBy(this, other, { it.hendelsestidspunkt }, { it.entitetId })
    }

    override fun finnesVedtakForRevurdering(
        id: HistoriskInfotrygdRevurderingId,
        transaksjon: TransactionContext?,
    ): Boolean =
        dbMetrics.timeQuery("finnesHistoriskInfotrygdRevurderingsvedtak") {
            (transaksjon ?: sessionFactory.newSessionContext()).withSession { session ->
                """
                    SELECT 1 FROM historisk_infotrygd_revurderingsvedtak
                    WHERE revurdering_id = :revurdering_id
                    LIMIT 1
                """.trimIndent().hent(mapOf("revurdering_id" to id.value), session) { true } ?: false
            }
        }

    override fun hentIverksatteMånedsresultater(
        sakId: UUID,
        periode: Periode,
        transaksjon: TransactionContext?,
    ): List<IverksatteMånedsresultater> =
        dbMetrics.timeQuery("hentIverksatteHistoriskeInfotrygdMånedsresultater") {
            (transaksjon ?: sessionFactory.newSessionContext()).withSession { session ->
                """
                    SELECT v.id, v.iverksatt, v.beregning
                    FROM historisk_infotrygd_revurderingsvedtak v
                    JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
                    WHERE r.sak_id = :sak_id
                      AND r.fra_og_med <= :til_og_med
                      AND r.til_og_med >= :fra_og_med
                    ORDER BY v.iverksatt, v.id
                """.trimIndent().hentListe(
                    mapOf(
                        "sak_id" to sakId,
                        "fra_og_med" to periode.fraOgMed,
                        "til_og_med" to periode.tilOgMed,
                    ),
                    session,
                ) { row ->
                    IverksatteMånedsresultater(
                        vedtakId = HistoriskInfotrygdRevurderingsvedtakId(row.uuid("id")),
                        iverksatt = row.tidspunkt("iverksatt"),
                        månedsresultater = HistoriskInfotrygdBeregningDbJson
                            .deserialize(row.string("beregning"))
                            .månedsresultater
                            .filterKeys { it overlapper periode },
                    )
                }
            }
        }

    override fun defaultTransactionContext(): TransactionContext = sessionFactory.newTransactionContext()

    private fun lagreNyBehandling(revurdering: HistoriskInfotrygdRevurdering, session: Session) {
        """
            INSERT INTO historisk_infotrygd_revurdering (
                id, sak_id, import_id, fra_og_med, til_og_med, status, saksbehandler,
                opprettet, oppdatert, vedtak_som_revurderes_maanedsvis,
                beregning, attesteringer, vedtaksbrevvalg, vedtaksbrev_fritekst,
                forhandsvarsel, simulering
            ) VALUES (
                :id, :sak_id, :import_id, :fra_og_med, :til_og_med, :status, :saksbehandler,
                :opprettet, :oppdatert,
                CAST(:vedtak_som_revurderes_maanedsvis AS JSONB), CAST(:historisk_beregning_json AS JSONB),
                CAST(:attesteringer AS JSONB), :vedtaksbrevvalg, :vedtaksbrev_fritekst,
                CAST(:forhandsvarsel AS JSONB), CAST(:simulering AS JSONB)
            )
        """.trimIndent().insert(
            mapOf(
                "id" to revurdering.id.value,
                "sak_id" to revurdering.sakId,
                "import_id" to revurdering.importId,
                "fra_og_med" to revurdering.periode.fraOgMed,
                "til_og_med" to revurdering.periode.tilOgMed,
                "status" to revurdering.status.name,
                "saksbehandler" to revurdering.saksbehandler.navIdent,
                "opprettet" to revurdering.opprettet,
                "oppdatert" to revurdering.oppdatert,
                "vedtak_som_revurderes_maanedsvis" to
                    HistoriskeVedtakSomRevurderesMånedsvisDbJson
                        .fromDomain(revurdering.vedtakSomRevurderesMånedsvis)
                        .serialize(),
                "historisk_beregning_json" to revurdering.beregning?.let {
                    HistoriskInfotrygdBeregningDbJson.fromDomain(it).serialize()
                },
                "attesteringer" to revurdering.attesteringer.serializeAttesteringer(),
                "vedtaksbrevvalg" to revurdering.vedtaksbrevvalg.tilDbverdi(),
                "vedtaksbrev_fritekst" to revurdering.vedtaksbrevFritekst,
                "forhandsvarsel" to revurdering.forhåndsvarsel.serializeForhåndsvarsel(),
                "simulering" to revurdering.simulering.serializeHistoriskSimulering(),
            ),
            session,
        )
    }

    private fun låsSak(sakId: UUID, session: Session) {
        val låstSakId = """
            SELECT id
            FROM sak
            WHERE id = :sak_id
            FOR UPDATE
        """.trimIndent().hent(mapOf("sak_id" to sakId), session) { it.uuid("id") }
        check(låstSakId == sakId) { "Fant ikke sak som skulle låses" }
    }

    private fun finnFørsteMånedMedIverksattHistoriskVedtak(
        revurdering: HistoriskInfotrygdRevurdering,
        session: Session,
    ): Måned? = """
        SELECT GREATEST(r.fra_og_med, :fra_og_med) AS overlapp_fra
        FROM historisk_infotrygd_revurderingsvedtak v
        JOIN historisk_infotrygd_revurdering r ON r.id = v.revurdering_id
        WHERE r.sak_id = :sak_id
          AND r.fra_og_med <= :til_og_med
          AND r.til_og_med >= :fra_og_med
        ORDER BY overlapp_fra
        LIMIT 1
    """.trimIndent().hent(
        mapOf(
            "sak_id" to revurdering.sakId,
            "fra_og_med" to revurdering.periode.fraOgMed,
            "til_og_med" to revurdering.periode.tilOgMed,
        ),
        session,
    ) { Måned.fra(YearMonth.from(it.localDate("overlapp_fra"))) }

    private fun finnOverlappendeÅpenBehandling(
        revurdering: HistoriskInfotrygdRevurdering,
        session: Session,
    ): HistoriskInfotrygdRevurdering? = """
        SELECT *
        FROM historisk_infotrygd_revurdering
        WHERE sak_id = :sak_id
          AND status NOT IN ('ATTESTERT', 'IVERKSATT', 'AVSLUTTET')
          AND fra_og_med <= :til_og_med
          AND til_og_med >= :fra_og_med
        LIMIT 1
    """.trimIndent().hent(
        mapOf(
            "sak_id" to revurdering.sakId,
            "fra_og_med" to revurdering.periode.fraOgMed,
            "til_og_med" to revurdering.periode.tilOgMed,
        ),
        session,
    ) { it.tilBehandlingRad().toDomain() }

    private fun Row.tilBehandlingRad() = BehandlingRad(
        id = HistoriskInfotrygdRevurderingId(uuid("id")),
        sakId = uuid("sak_id"),
        importId = uuid("import_id"),
        periode = Periode.create(localDate("fra_og_med"), localDate("til_og_med")),
        status = HistoriskInfotrygdRevurderingStatus.valueOf(string("status")),
        saksbehandler = NavIdentBruker.Saksbehandler(string("saksbehandler")),
        opprettet = tidspunkt("opprettet"),
        oppdatert = tidspunkt("oppdatert"),
        avslutningsbegrunnelse = if (string("status") == HistoriskInfotrygdRevurderingStatus.AVSLUTTET.name) {
            stringOrNull("begrunnelse")
        } else {
            null
        },
        vedtaksbrevvalg = string("vedtaksbrevvalg").tilVedtaksbrevvalg(),
        vedtaksbrevFritekst = stringOrNull("vedtaksbrev_fritekst"),
        vedtakSomRevurderesMånedsvis = HistoriskeVedtakSomRevurderesMånedsvisDbJson.deserialize(
            string("vedtak_som_revurderes_maanedsvis"),
        ),
        beregning = stringOrNull("beregning")?.let(HistoriskInfotrygdBeregningDbJson::deserialize),
        attesteringer = string("attesteringer").deserializeAttesteringer(),
        forhåndsvarsel = string("forhandsvarsel").deserializeForhåndsvarsel(),
        simulering = stringOrNull("simulering").deserializeHistoriskSimulering(),
    )

    private data class BehandlingRad(
        val id: HistoriskInfotrygdRevurderingId,
        val sakId: UUID,
        val importId: UUID,
        val periode: Periode,
        val status: HistoriskInfotrygdRevurderingStatus,
        val saksbehandler: NavIdentBruker.Saksbehandler,
        val opprettet: Tidspunkt,
        val oppdatert: Tidspunkt,
        val avslutningsbegrunnelse: String?,
        val vedtaksbrevvalg: HistoriskInfotrygdVedtaksbrevvalg,
        val vedtaksbrevFritekst: String?,
        val vedtakSomRevurderesMånedsvis: HistoriskeVedtakSomRevurderesMånedsvis,
        val beregning: HistoriskInfotrygdBeregning?,
        val attesteringer: List<HistoriskInfotrygdAttestering>,
        val forhåndsvarsel: no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdForhåndsvarsel,
        val simulering: HistoriskInfotrygdSimulering?,
    ) {
        fun toDomain() =
            HistoriskInfotrygdRevurdering(
                id = id,
                sakId = sakId,
                importId = importId,
                periode = periode,
                status = status,
                saksbehandler = saksbehandler,
                opprettet = opprettet,
                oppdatert = oppdatert,
                avslutningsbegrunnelse = avslutningsbegrunnelse,
                vedtaksbrevvalg = vedtaksbrevvalg,
                vedtaksbrevFritekst = vedtaksbrevFritekst,
                vedtakSomRevurderesMånedsvis = vedtakSomRevurderesMånedsvis,
                beregning = beregning,
                attesteringer = attesteringer,
                forhåndsvarsel = forhåndsvarsel,
                simulering = simulering,
            )
    }
}

private fun HistoriskInfotrygdVedtaksbrevvalg.tilDbverdi(): String = when (this) {
    HistoriskInfotrygdVedtaksbrevvalg.IKKE_VALGT -> "IKKE_VALGT"
    HistoriskInfotrygdVedtaksbrevvalg.SEND -> "SEND"
    HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND -> "IKKE_SEND"
}

private fun String.tilVedtaksbrevvalg(): HistoriskInfotrygdVedtaksbrevvalg = when (this) {
    "IKKE_VALGT" -> HistoriskInfotrygdVedtaksbrevvalg.IKKE_VALGT
    "SEND" -> HistoriskInfotrygdVedtaksbrevvalg.SEND
    "IKKE_SEND" -> HistoriskInfotrygdVedtaksbrevvalg.IKKE_SEND
    else -> error("Ukjent historisk vedtaksbrevvalg: $this")
}
