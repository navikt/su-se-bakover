package no.nav.su.se.bakover.database.klage

import arrow.core.getOrElse
import behandling.klage.domain.FormkravTilKlage
import behandling.klage.domain.KlageId
import behandling.klage.domain.Klagehjemler
import behandling.klage.domain.VERSJON
import behandling.klage.domain.VurderingerTilKlage
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import kotliquery.Row
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.infrastructure.persistence.DbMetrics
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionContext.Companion.withSession
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresSessionFactory
import no.nav.su.se.bakover.common.infrastructure.persistence.PostgresTransactionContext.Companion.withTransaction
import no.nav.su.se.bakover.common.infrastructure.persistence.Session
import no.nav.su.se.bakover.common.infrastructure.persistence.booleanOrNull
import no.nav.su.se.bakover.common.infrastructure.persistence.hent
import no.nav.su.se.bakover.common.infrastructure.persistence.hentListe
import no.nav.su.se.bakover.common.infrastructure.persistence.insert
import no.nav.su.se.bakover.common.infrastructure.persistence.oppdatering
import no.nav.su.se.bakover.common.infrastructure.persistence.tidspunkt
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.common.persistence.SessionContext
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.database.attestering.toAttesteringshistorikk
import no.nav.su.se.bakover.database.attestering.toDatabaseJson
import no.nav.su.se.bakover.database.klage.AvsluttetKlageJson.Companion.toAvsluttetKlageJson
import no.nav.su.se.bakover.database.klage.KlagePostgresRepo.Svarord.Companion.tilDatabaseType
import no.nav.su.se.bakover.database.klage.KlagePostgresRepo.Tilstand.Companion.databasetype
import no.nav.su.se.bakover.database.klage.KlagePostgresRepo.VedtaksvurderingJson.Companion.toJson
import no.nav.su.se.bakover.database.klage.KlagePostgresRepo.VedtaksvurderingJson.OversendtKa.Hjemmel.Companion.toDatabasetype
import no.nav.su.se.bakover.database.klage.klageinstans.KlageinstanshendelsePostgresRepo
import no.nav.su.se.bakover.domain.klage.AvsluttetKlage
import no.nav.su.se.bakover.domain.klage.AvvistKlage
import no.nav.su.se.bakover.domain.klage.FerdigstiltOmgjortKlage
import no.nav.su.se.bakover.domain.klage.IverksattAvvistKlage
import no.nav.su.se.bakover.domain.klage.Klage
import no.nav.su.se.bakover.domain.klage.KlageRepo
import no.nav.su.se.bakover.domain.klage.KlageTilAttestering
import no.nav.su.se.bakover.domain.klage.Klageinstanshendelser
import no.nav.su.se.bakover.domain.klage.OpprettetKlage
import no.nav.su.se.bakover.domain.klage.OversendtKlage
import no.nav.su.se.bakover.domain.klage.OversendtKlageUtenKlageinstanshendelse
import no.nav.su.se.bakover.domain.klage.VilkårsvurdertKlage
import no.nav.su.se.bakover.domain.klage.VurdertKlage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

internal class KlagePostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
    private val dbMetrics: DbMetrics,
    private val klageinstanshendelsePostgresRepo: KlageinstanshendelsePostgresRepo,
) : KlageRepo {

    override fun lagre(klage: Klage, transactionContext: TransactionContext) {
        dbMetrics.timeQuery("lagreKlage") {
            transactionContext.withTransaction { transaction ->
                when (klage) {
                    is OpprettetKlage -> lagreOpprettetKlage(klage, transaction)

                    is VilkårsvurdertKlage.Påbegynt -> lagreVilkårsvurdertKlage(klage, transaction)
                    is VilkårsvurdertKlage.Utfylt -> lagreVilkårsvurdertKlage(klage, transaction)
                    is VilkårsvurdertKlage.Bekreftet -> lagreVilkårsvurdertKlage(klage, transaction)

                    is VurdertKlage -> lagreVurdertKlage(klage, transaction)

                    is AvvistKlage -> lagreAvvistKlage(klage, transaction)

                    is KlageTilAttestering -> lagreTilAttestering(klage, transaction)
                    is FerdigstiltOmgjortKlage -> lagreFerdigstiltKlage(klage, transaction)

                    is OversendtKlage -> lagreOversendtKlage(klage, transaction)
                    is IverksattAvvistKlage -> lagreIverksattAvvistKlage(klage, transaction)
                    is AvsluttetKlage -> lagreAvsluttetKlage(klage, transaction)
                }
            }
        }
    }

    override fun oppdaterFritekstTilBrev(
        klage: KlageTilAttestering,
        fritekst: String,
        transactionContext: TransactionContext,
    ): Boolean {
        return dbMetrics.timeQuery("oppdaterKlagebrev") {
            transactionContext.withTransaction { transaction ->
                val antallOppdaterte = """
                update klage
                set fritekstTilBrev = :fritekst
                where id = :id
                  and type = :forventetType
                  and saksbehandler = :saksbehandler
                """.trimIndent().oppdatering(
                    params = mapOf(
                        "id" to klage.id.value,
                        "fritekst" to fritekst,
                        "forventetType" to klage.databasetype(),
                        "saksbehandler" to klage.saksbehandler,
                    ),
                    session = transaction,
                )

                antallOppdaterte == 1
            }
        }
    }

    private fun lagreOpprettetKlage(klage: OpprettetKlage, session: Session) {
        """
            insert into klage(id,  sakid, sakstype,  opprettet,  journalpostid,  oppgaveid,  saksbehandler,  datoKlageMottatt,  type, versjon, infotrygdSakId)
                      values(:id, :sakid, :sakstype, :opprettet, :journalpostid, :oppgaveid, :saksbehandler, :datoKlageMottatt, :type, :versjon, :infotrygdSakId)
        """.trimIndent()
            .insert(
                params = mapOf(
                    "id" to klage.id.value,
                    "sakid" to klage.sakId,
                    "sakstype" to klage.sakstype.value,
                    "opprettet" to klage.opprettet,
                    "journalpostid" to klage.journalpostId,
                    "oppgaveid" to klage.oppgaveId,
                    "saksbehandler" to klage.saksbehandler,
                    "datoKlageMottatt" to klage.datoKlageMottatt,
                    "type" to klage.databasetype(),
                    "versjon" to VERSJON,
                    "infotrygdSakId" to klage.infotrygdSakId,
                ),
                session = session,
            )
    }

    private fun lagreVilkårsvurdertKlage(klage: VilkårsvurdertKlage, session: Session) {
        """
            update klage set
                oppgaveid=:oppgaveid,
                saksbehandler=:saksbehandler,
                type=:type,
                attestering = to_jsonb(:attestering::jsonb),
                vedtakId=:vedtakId,
                innenforFristen=:innenforFristen,
                innenforFristen_begrunnelse=:innenforFristen_begrunnelse,
                klagesDetPåKonkreteElementerIVedtaket=:klagesDetPaaKonkreteElementerIVedtaket,
                klagesDetPaaKonkreteElementerIVedtaket_begrunnelse=:klagesDetPaaKonkreteElementerIVedtaket_begrunnelse,
                erUnderskrevet=:erUnderskrevet,
                erUnderskrevet_begrunnelse=:erUnderskrevet_begrunnelse,
                fremsattrettsligklageinteresse=:fremsattrettsligklageinteresse,
                fremsattrettsligklageinteresse_begrunnelse=:fremsattrettsligklageinteresse_begrunnelse,
                infotrygdSakId=:infotrygdSakId
            where id=:id
        """.trimIndent()
            .oppdatering(
                mapOf(
                    "id" to klage.id.value,
                    "oppgaveid" to klage.oppgaveId,
                    "saksbehandler" to klage.saksbehandler,
                    "type" to klage.databasetype(),
                    "attestering" to klage.attesteringer.toDatabaseJson(),
                    "vedtakId" to klage.vilkårsvurderinger.vedtakId,
                    "innenforFristen" to klage.vilkårsvurderinger.innenforFristen?.svar?.tilDatabaseType(),
                    "innenforFristen_begrunnelse" to klage.vilkårsvurderinger.innenforFristen?.begrunnelse,
                    "klagesDetPaaKonkreteElementerIVedtaket" to klage.vilkårsvurderinger.klagesDetPåKonkreteElementerIVedtaket?.svar,
                    "klagesDetPaaKonkreteElementerIVedtaket_begrunnelse" to klage.vilkårsvurderinger.klagesDetPåKonkreteElementerIVedtaket?.begrunnelse,
                    "erUnderskrevet" to klage.vilkårsvurderinger.erUnderskrevet?.svar?.tilDatabaseType(),
                    "erUnderskrevet_begrunnelse" to klage.vilkårsvurderinger.erUnderskrevet?.begrunnelse,
                    "fremsattrettsligklageinteresse" to klage.vilkårsvurderinger.fremsattRettsligKlageinteresse?.svar?.tilDatabaseType(),
                    "fremsattrettsligklageinteresse_begrunnelse" to klage.vilkårsvurderinger.fremsattRettsligKlageinteresse?.begrunnelse,
                    "infotrygdSakId" to klage.infotrygdSakId,
                ),
                session,
            )
    }

    private fun lagreVurdertKlage(klage: VurdertKlage, session: Session) {
        """
            update klage set
                oppgaveid=:oppgaveid,
                saksbehandler=:saksbehandler,
                type=:type,
                attestering=to_jsonb(:attestering::jsonb),
                vedtakId=:vedtakId,
                innenforFristen=:innenforFristen,
                innenforFristen_begrunnelse=:innenforFristen_begrunnelse,
                klagesDetPåKonkreteElementerIVedtaket=:klagesDetPaaKonkreteElementerIVedtaket,
                klagesDetPaaKonkreteElementerIVedtaket_begrunnelse=:klagesDetPaaKonkreteElementerIVedtaket_begrunnelse,
                erUnderskrevet=:erUnderskrevet,
                fritekstTilBrev=:fritekstTilBrev,
                erUnderskrevet_begrunnelse=:erUnderskrevet_begrunnelse,
                fremsattrettsligklageinteresse=:fremsattrettsligklageinteresse,
                fremsattrettsligklageinteresse_begrunnelse=:fremsattrettsligklageinteresse_begrunnelse,
                vedtaksvurdering=to_jsonb(:vedtaksvurdering::jsonb),
                infotrygdSakId=:infotrygdSakId
            where id=:id
        """.trimIndent()
            .oppdatering(
                mapOf(
                    "id" to klage.id.value,
                    "oppgaveid" to klage.oppgaveId,
                    "saksbehandler" to klage.saksbehandler,
                    "type" to klage.databasetype(),
                    "vedtakId" to klage.vilkårsvurderinger.vedtakId,
                    "fritekstTilBrev" to klage.fritekstTilBrev,
                    "innenforFristen" to klage.vilkårsvurderinger.innenforFristen.svar.tilDatabaseType(),
                    "innenforFristen_begrunnelse" to klage.vilkårsvurderinger.innenforFristen.begrunnelse,
                    "klagesDetPaaKonkreteElementerIVedtaket" to klage.vilkårsvurderinger.klagesDetPåKonkreteElementerIVedtaket.svar,
                    "klagesDetPaaKonkreteElementerIVedtaket_begrunnelse" to klage.vilkårsvurderinger.klagesDetPåKonkreteElementerIVedtaket.begrunnelse,
                    "erUnderskrevet" to klage.vilkårsvurderinger.erUnderskrevet.svar.tilDatabaseType(),
                    "erUnderskrevet_begrunnelse" to klage.vilkårsvurderinger.erUnderskrevet.begrunnelse,
                    "fremsattrettsligklageinteresse" to klage.vilkårsvurderinger.fremsattRettsligKlageinteresse?.svar?.tilDatabaseType(),
                    "fremsattrettsligklageinteresse_begrunnelse" to klage.vilkårsvurderinger.fremsattRettsligKlageinteresse?.begrunnelse,
                    "vedtaksvurdering" to klage.vurderinger.vedtaksvurdering?.toJson(),
                    "attestering" to klage.attesteringer.toDatabaseJson(),
                    "infotrygdSakId" to klage.infotrygdSakId,
                ),
                session,
            )
    }

    private fun lagreAvvistKlage(klage: AvvistKlage, session: Session) {
        """
            UPDATE
                klage
            SET
                type=:type,
                attestering=to_jsonb(:attestering::jsonb),
                fritekstTilBrev=:fritekst,
                saksbehandler=:saksbehandler,
                infotrygdSakId=:infotrygdSakId
            WHERE
                id=:id
        """.trimIndent().oppdatering(
            mapOf(
                "id" to klage.id.value,
                "type" to klage.databasetype(),
                "attestering" to klage.attesteringer.toDatabaseJson(),
                "fritekst" to klage.fritekstTilVedtaksbrev,
                "saksbehandler" to klage.saksbehandler,
                "infotrygdSakId" to klage.infotrygdSakId,
            ),
            session,
        )
    }

    private fun lagreTilAttestering(klage: KlageTilAttestering, session: Session) {
        val fritekst = when (klage) {
            is KlageTilAttestering.Avvist -> klage.fritekstTilVedtaksbrev
            is KlageTilAttestering.Vurdert -> klage.vurderinger.fritekstTilOversendelsesbrev
        }

        """
            update
                klage
            set
                oppgaveid=:oppgaveid,
                type=:type,
                saksbehandler=:saksbehandler,
                attestering=to_jsonb(:attestering::jsonb),
                fritekstTilBrev=:fritekst,
                infotrygdSakId=:infotrygdSakId
            where id=:id
        """.trimIndent()
            .oppdatering(
                mapOf(
                    "id" to klage.id.value,
                    "oppgaveid" to klage.oppgaveId,
                    "type" to klage.databasetype(),
                    "saksbehandler" to klage.saksbehandler,
                    "attestering" to klage.attesteringer.toDatabaseJson(),
                    "infotrygdSakId" to klage.infotrygdSakId,
                    "fritekst" to fritekst,
                ),
                session,
            )
    }

    private fun lagreFerdigstiltKlage(klage: FerdigstiltOmgjortKlage, session: Session) {
        """
            update
                klage
            set
                oppgaveid=:oppgaveid,
                type=:type,
                saksbehandler=:saksbehandler,
                datoklageferdigstilt=:datoklageferdigstilt,
                infotrygdSakId=:infotrygdSakId
            where id=:id
        """.trimIndent()
            .oppdatering(
                mapOf(
                    "id" to klage.id.value,
                    "oppgaveid" to klage.oppgaveId,
                    "type" to klage.databasetype(),
                    "saksbehandler" to klage.saksbehandler,
                    "datoklageferdigstilt" to klage.datoklageferdigstilt,
                    "infotrygdSakId" to klage.infotrygdSakId,
                ),
                session,
            )
    }

    private fun lagreOversendtKlage(klage: OversendtKlage, session: Session) {
        """
            update
                klage
            set
                oppgaveid=:oppgaveid,
                type=:type,
                attestering=to_jsonb(:attestering::jsonb),
                infotrygdSakId=:infotrygdSakId
            where id=:id
        """.trimIndent()
            .oppdatering(
                mapOf(
                    "id" to klage.id.value,
                    "oppgaveid" to klage.oppgaveId,
                    "type" to klage.databasetype(),
                    "attestering" to klage.attesteringer.toDatabaseJson(),
                    "infotrygdSakId" to klage.infotrygdSakId,
                ),
                session,
            )
    }

    private fun lagreIverksattAvvistKlage(klage: IverksattAvvistKlage, session: Session) {
        """
            UPDATE
                klage
            SET
                type=:type,
                attestering=to_jsonb(:attestering::jsonb),
                infotrygdSakId=:infotrygdSakId
            WHERE
                id=:id
        """.trimIndent().oppdatering(
            mapOf(
                "id" to klage.id.value,
                "type" to klage.databasetype(),
                "attestering" to klage.attesteringer.toDatabaseJson(),
                "infotrygdSakId" to klage.infotrygdSakId,
            ),
            session,
        )
    }

    private fun lagreAvsluttetKlage(klage: AvsluttetKlage, session: Session) {
        // Dette vil overskrive saksbehandler for klagens forrigeSteg, siden vi kun har en enkelt `text` i databasetabellen som representerer en saksbehandler.
        """
            UPDATE
                klage
            SET
                saksbehandler=:saksbehandler,
                type=:type,
                avsluttet=to_jsonb(:avsluttet::jsonb),
                infotrygdSakId=:infotrygdSakId
            WHERE
                id=:id
        """.trimIndent().oppdatering(
            mapOf(
                "id" to klage.id.value,
                "saksbehandler" to klage.saksbehandler,
                "avsluttet" to klage.toAvsluttetKlageJson(),
                "type" to klage.databasetype(),
                "infotrygdSakId" to klage.infotrygdSakId,
            ),
            session,
        )
    }

    override fun hentKlage(klageId: KlageId): Klage? {
        return dbMetrics.timeQuery("hentKlageForId") {
            sessionFactory.withSession { session ->
                hentKlage(klageId, session)
            }
        }
    }

    internal fun hentKlage(klageId: KlageId, session: Session): Klage? {
        return "select k.*, s.fnr, s.saksnummer  from klage k inner join sak s on s.id = k.sakId where k.id=:id".trimIndent()
            .hent(
                params = mapOf("id" to klageId.value),
                session = session,
            ) { rowToKlage(it, session) }
    }

    override fun hentKlager(sakid: UUID, sessionContext: SessionContext): List<Klage> {
        return dbMetrics.timeQuery("hentKlager") {
            sessionContext.withSession { session ->
                """
                    select k.*, s.fnr, s.saksnummer  from klage k inner join sak s on s.id = k.sakId where k.sakid=:sakid order by k.opprettet
                """.trimIndent().hentListe(
                    mapOf(
                        "sakid" to sakid,
                    ),
                    session,
                ) { rowToKlage(it, session) }
            }
        }
    }

    override fun hentOversendteKlagerUtenKlageinstanshendelserFør(
        grense: Tidspunkt,
    ): List<OversendtKlageUtenKlageinstanshendelse> {
        return dbMetrics.timeQuery("hentOversendteKlagerUtenKlageinstanshendelserFør") {
            sessionFactory.withSession { session ->
                """
                    select k.id, k.sakid, k.attestering
                    from klage k
                    where k.type = 'oversendt'
                      and k.opprettet < :grense
                      and not exists (
                          select 1
                          from klageinstanshendelse h
                          where h.utlest_klageid = k.id
                      )
                """.trimIndent().hentListe(
                    params = mapOf(
                        "grense" to grense,
                    ),
                    session = session,
                ) { row ->
                    val oversendelsestidspunkt = row.string("attestering")
                        .toAttesteringshistorikk()
                        .hentSisteIverksatteAttesteringOrNull()
                        ?.opprettet
                        ?: error("Oversendt klage mangler iverksatt attestering")
                    Pair(
                        OversendtKlageUtenKlageinstanshendelse(
                            klageId = KlageId(row.uuid("id")),
                            sakId = row.uuid("sakid"),
                        ),
                        oversendelsestidspunkt,
                    )
                }.filter {
                    it.second.instant.isBefore(grense.instant)
                }.map { it.first }
            }
        }
    }

    override fun hentVedtaksbrevDatoSomDetKlagesPå(klageId: KlageId): LocalDate? {
        return dbMetrics.timeQuery("hentVedtaksbrevDatoSomDetKlagesPå") {
            sessionFactory.withSession {
                """
                select d.opprettet::date as vedtaksbrevdato
                  from klage k
                  join vedtak v on k.vedtakid = v.id
                  join dokument d on d.vedtakid = v.id
                  where k.id = :id
                  and d.duplikatAv is null
                  and d.er_kopi = false
                """.trimIndent()
                    .hent(mapOf("id" to klageId.value), it) { row ->
                        row.string("vedtaksbrevdato").let {
                            LocalDate.parse(it, DateTimeFormatter.ofPattern("yyyy-MM-dd")) // Eksempel: 2022-10-17
                        }
                    }
            }
        }
    }

    override fun knyttMotOmgjøring(klageId: KlageId, behandlingId: UUID, sessionContext: SessionContext, forventetBehandlingId: UUID?, validerEksisterendeKobling: Boolean) {
        return dbMetrics.timeQuery("knyttKlageMotOmgjøring") {
            sessionContext.withSession { session ->
                val antallOppdaterteRader = """
                    update klage set
                    behandlingId=:behandlingId
                    where id=:id
                    and (
                        not :validerEksisterendeKobling
                        or behandlingId is not distinct from :forventetBehandlingId
                    )
                """.trimIndent()
                    .oppdatering(
                        mapOf(
                            "id" to klageId.value,
                            "behandlingId" to behandlingId,
                            "forventetBehandlingId" to forventetBehandlingId,
                            "validerEksisterendeKobling" to validerEksisterendeKobling,
                        ),
                        session,
                    )
                if (validerEksisterendeKobling) {
                    check(antallOppdaterteRader == 1) {
                        "Klagekoblingen har blitt endret"
                    }
                }
            }
        }
    }

    override fun fjernKoblingMotOmgjøring(
        klageId: KlageId,
        behandlingId: UUID,
        sessionContext: SessionContext,
    ) {
        return dbMetrics.timeQuery("fjernKoblingMotOmgjøring") {
            sessionContext.withSession { session ->
                """
                    update klage set
                    behandlingId=null
                    where id=:id
                    and behandlingId=:behandlingId
                """.trimIndent()
                    .oppdatering(
                        mapOf(
                            "id" to klageId.value,
                            "behandlingId" to behandlingId,
                        ),
                        session,
                    )
            }
        }
    }

    override fun defaultSessionContext(): SessionContext {
        return sessionFactory.newSessionContext()
    }

    override fun defaultTransactionContext(): TransactionContext {
        return sessionFactory.newTransactionContext()
    }

    private fun rowToKlage(row: Row, session: Session): Klage {
        val id = KlageId(row.uuid("id"))
        val opprettet: Tidspunkt = row.tidspunkt("opprettet")
        val sakId: UUID = row.uuid("sakid")
        val saksnummer = Saksnummer(row.long("saksnummer"))
        val sakstype = Sakstype.from(row.string("sakstype"))
        val infotrygdSakId = row.stringOrNull("infotrygdSakId")
        val fnr = Fnr(row.string("fnr"))
        val journalpostId = JournalpostId(row.string("journalpostid"))
        val oppgaveId = OppgaveId(row.string("oppgaveId"))
        val datoKlageMottatt = row.localDate("datoKlageMottatt")
        val saksbehandler: NavIdentBruker.Saksbehandler = NavIdentBruker.Saksbehandler(row.string("saksbehandler"))
        val versjon = row.int("versjon")
        val attesteringer = row.string("attestering").toAttesteringshistorikk()
        val klageinstanshendelser =
            Klageinstanshendelser.create(
                klageinstanshendelsePostgresRepo.hentProsesserteKlageinstanshendelser(
                    id,
                    session,
                ),
            )
        /*
            Det er 5 innslag i prod som bruker denne, må avklares før den kan brukes til andre ting.
            row.stringOrNull("begrunnelse") har vært i bruk og inneholder data i prod som aldri blir vist frem. Dataen kom inn på en måte som er slettet for lengst.
         */

        val formkravTilKlage = FormkravTilKlage.create(
            vedtakId = row.uuidOrNull("vedtakId"),
            innenforFristen = row.stringOrNull("innenforFristen")?.let { svar ->
                FormkravTilKlage.SvarMedBegrunnelse(
                    svar = FormkravTilKlage.Svarord.valueOf(svar),
                    begrunnelse = row.stringOrNull("innenforFristen_begrunnelse"),
                )
            },
            klagesDetPåKonkreteElementerIVedtaket = row.booleanOrNull("klagesDetPåKonkreteElementerIVedtaket")?.let { svar ->
                FormkravTilKlage.BooleanMedBegrunnelse(
                    svar = svar,
                    begrunnelse = row.stringOrNull("klagesDetPaaKonkreteElementerIVedtaket_begrunnelse"),
                )
            },
            erUnderskrevet = row.stringOrNull("erUnderskrevet")?.let { svar ->
                FormkravTilKlage.SvarMedBegrunnelse(
                    svar = FormkravTilKlage.Svarord.valueOf(svar),
                    begrunnelse = row.stringOrNull("erUnderskrevet_begrunnelse"),
                )
            },
            fremsattRettsligKlageinteresse = row.stringOrNull("fremsattrettsligklageinteresse")?.let { svar ->
                FormkravTilKlage.SvarMedBegrunnelse(
                    svar = FormkravTilKlage.Svarord.valueOf(svar),
                    begrunnelse = row.stringOrNull("fremsattrettsligklageinteresse_begrunnelse"),
                )
            },
            versjon = versjon,
            infotrygdSakId = infotrygdSakId,
        )

        val fritekstTilBrev = row.stringOrNull("fritekstTilBrev")
        val vedtaksvurdering = row.stringOrNull("vedtaksvurdering")?.let {
            deserialize<VedtaksvurderingJson>(it).toDomain()
        }
        val behandlingId = row.uuidOrNull("behandlingId")
        val vurderinger = if (vedtaksvurdering == null) {
            null
        } else {
            VurderingerTilKlage.create(
                fritekstTilOversendelsesbrev = fritekstTilBrev,
                vedtaksvurdering = vedtaksvurdering,
            )
        }

        fun bekreftetVilkårsvurdertKlageTilVurdering(): VilkårsvurdertKlage.Bekreftet.TilVurdering {
            val formkravUtfylt = formkravTilKlage as? FormkravTilKlage.Utfylt ?: throw IllegalStateException("Klageid: $id med saksnummer $saksnummer formkravTilKlage $formkravTilKlage")
            return VilkårsvurdertKlage.Bekreftet.TilVurdering(
                id = id,
                opprettet = opprettet,
                sakId = sakId,
                saksnummer = saksnummer,
                fnr = fnr,
                journalpostId = journalpostId,
                oppgaveId = oppgaveId,
                saksbehandler = saksbehandler,
                vilkårsvurderinger = formkravUtfylt,
                vurderinger = vurderinger,
                attesteringer = attesteringer,
                datoKlageMottatt = datoKlageMottatt,
                klageinstanshendelser = klageinstanshendelser,
                sakstype = sakstype,
                infotrygdSakId = infotrygdSakId,
            )
        }

        fun bekreftetAvvistVilkårsvurdertKlage(): VilkårsvurdertKlage.Bekreftet.Avvist {
            val formkravUtfylt = formkravTilKlage as? FormkravTilKlage.Utfylt ?: throw IllegalStateException("Klageid: $id med saksnummer $saksnummer formkravTilKlage $formkravTilKlage")
            return VilkårsvurdertKlage.Bekreftet.Avvist(
                id = id,
                opprettet = opprettet,
                sakId = sakId,
                saksnummer = saksnummer,
                fnr = fnr,
                journalpostId = journalpostId,
                oppgaveId = oppgaveId,
                saksbehandler = saksbehandler,
                vilkårsvurderinger = formkravUtfylt,
                attesteringer = attesteringer,
                datoKlageMottatt = datoKlageMottatt,
                fritekstTilAvvistVedtaksbrev = fritekstTilBrev,
                sakstype = sakstype,
                infotrygdSakId = infotrygdSakId,
            )
        }

        fun avvistKlage() = AvvistKlage(
            forrigeSteg = bekreftetAvvistVilkårsvurdertKlage(),
            saksbehandler = saksbehandler,
            fritekstTilVedtaksbrev = fritekstTilBrev
                ?: throw IllegalStateException("Fritekst må være utfylt for en avvist klage som er til attestering. id: $id"),
            sakstype = sakstype,
        )

        fun påbegyntVurdertKlage() = VurdertKlage.Påbegynt(
            forrigeSteg = bekreftetVilkårsvurdertKlageTilVurdering(),
            saksbehandler = saksbehandler,
            // En påbegynt klage kan ikke ha utfylte vurderinger (det vil være de tilfellene da Påbegynt er representert som forrigeSteg
            vurderinger = if (vurderinger == null || vurderinger is VurderingerTilKlage.Utfylt) VurderingerTilKlage.empty() else vurderinger as VurderingerTilKlage.Påbegynt,
            sakstype = sakstype,
        )

        fun utfyltVurdertKlage() = VurdertKlage.Utfylt.createUtfylt(
            forrigeSteg = påbegyntVurdertKlage(),
            saksbehandler = saksbehandler,
            vurderinger = vurderinger as VurderingerTilKlage.Utfylt,
            sakstype = sakstype,
        )

        fun bekreftetVurdertKlage() = VurdertKlage.Bekreftet.createBekreftet(
            forrigeSteg = utfyltVurdertKlage(),
            saksbehandler = saksbehandler,
            sakstype = sakstype,
        )

        fun avvistKlageTilAttestering() = KlageTilAttestering.Avvist(
            forrigeSteg = avvistKlage(),
            saksbehandler = saksbehandler,
            sakstype = sakstype,
        )

        fun vurdertKlageTilAttestering() = KlageTilAttestering.Vurdert(
            forrigeSteg = bekreftetVurdertKlage() as VurdertKlage.BekreftetTilOversending,
            saksbehandler = saksbehandler,
            sakstype = sakstype,
        )

        val klage = when (val tilstand = Tilstand.fromString(row.string("type"))) {
            Tilstand.OPPRETTET -> OpprettetKlage(
                id = id,
                opprettet = opprettet,
                sakId = sakId,
                saksnummer = saksnummer,
                fnr = fnr,
                journalpostId = journalpostId,
                oppgaveId = oppgaveId,
                saksbehandler = saksbehandler,
                datoKlageMottatt = datoKlageMottatt,
                sakstype = sakstype,
                infotrygdSakId = infotrygdSakId,
            )
            Tilstand.VILKÅRSVURDERT_PÅBEGYNT -> {
                val formkravPåbegynt = formkravTilKlage as? FormkravTilKlage.Påbegynt ?: throw IllegalStateException("Klageid: $id med saksnummer $saksnummer formkravTilKlage $formkravTilKlage tilstand $tilstand har ikke påbegynte formkrav")
                VilkårsvurdertKlage.Påbegynt(
                    id = id,
                    opprettet = opprettet,
                    sakId = sakId,
                    saksnummer = saksnummer,
                    fnr = fnr,
                    journalpostId = journalpostId,
                    oppgaveId = oppgaveId,
                    saksbehandler = saksbehandler,
                    vilkårsvurderinger = formkravPåbegynt,
                    attesteringer = attesteringer,
                    datoKlageMottatt = datoKlageMottatt,
                    sakstype = sakstype,
                    infotrygdSakId = infotrygdSakId,
                )
            }
            Tilstand.VILKÅRSVURDERT_UTFYLT_TIL_VURDERING -> {
                val formkravUtfylt = formkravTilKlage as? FormkravTilKlage.Utfylt ?: throw IllegalStateException("Klageid: $id med saksnummer $saksnummer formkravTilKlage $formkravTilKlage tilstand $tilstand har ikke utfylt formkrav")
                VilkårsvurdertKlage.Utfylt.TilVurdering(
                    id = id,
                    opprettet = opprettet,
                    sakId = sakId,
                    saksnummer = saksnummer,
                    fnr = fnr,
                    journalpostId = journalpostId,
                    oppgaveId = oppgaveId,
                    saksbehandler = saksbehandler,
                    vilkårsvurderinger = formkravUtfylt,
                    vurderinger = vurderinger,
                    attesteringer = attesteringer,
                    datoKlageMottatt = datoKlageMottatt,
                    klageinstanshendelser = klageinstanshendelser,
                    sakstype = sakstype,
                    infotrygdSakId = infotrygdSakId,
                )
            }
            Tilstand.VILKÅRSVURDERT_UTFYLT_AVVIST -> {
                val formkravUtfylt = formkravTilKlage as? FormkravTilKlage.Utfylt ?: throw IllegalStateException("Klageid: $id med saksnummer $saksnummer formkravTilKlage $formkravTilKlage tilstand $tilstand har ikke utfylt formkrav")
                VilkårsvurdertKlage.Utfylt.Avvist(
                    id = id,
                    opprettet = opprettet,
                    sakId = sakId,
                    saksnummer = saksnummer,
                    fnr = fnr,
                    journalpostId = journalpostId,
                    oppgaveId = oppgaveId,
                    saksbehandler = saksbehandler,
                    vilkårsvurderinger = formkravUtfylt,
                    attesteringer = attesteringer,
                    datoKlageMottatt = datoKlageMottatt,
                    fritekstTilVedtaksbrev = fritekstTilBrev,
                    sakstype = sakstype,
                    infotrygdSakId = infotrygdSakId,
                )
            }
            Tilstand.VILKÅRSVURDERT_BEKREFTET_TIL_VURDERING -> bekreftetVilkårsvurdertKlageTilVurdering()
            Tilstand.VILKÅRSVURDERT_BEKREFTET_AVVIST -> bekreftetAvvistVilkårsvurdertKlage()
            Tilstand.VURDERT_PÅBEGYNT -> påbegyntVurdertKlage()
            Tilstand.VURDERT_UTFYLT -> utfyltVurdertKlage()
            Tilstand.VURDERT_BEKREFTET -> bekreftetVurdertKlage()
            Tilstand.AVVIST -> avvistKlage()
            Tilstand.TIL_ATTESTERING_TIL_VURDERING -> vurdertKlageTilAttestering()
            Tilstand.TIL_ATTESTERING_AVVIST -> avvistKlageTilAttestering()
            Tilstand.OVERSENDT -> OversendtKlage(
                forrigeSteg = vurdertKlageTilAttestering(),
                attesteringer = attesteringer,
                klageinstanshendelser = klageinstanshendelser,
                sakstype = sakstype,
                behandlingId = behandlingId,
            )
            Tilstand.IVERKSATT_AVVIST -> IverksattAvvistKlage(
                forrigeSteg = avvistKlageTilAttestering(),
                attesteringer = attesteringer,
                sakstype = sakstype,
            )

            Tilstand.OMGJORT -> FerdigstiltOmgjortKlage(
                forrigeSteg = bekreftetVurdertKlage() as VurdertKlage.BekreftetBehandlesIVedtaksinstans,
                sakstype = sakstype,
                klageinstanshendelser = klageinstanshendelser,
                behandlingId = behandlingId,
                saksbehandler = saksbehandler,
                datoklageferdigstilt = row.tidspunkt("datoklageferdigstilt"),
            )

            Tilstand.AVSLUTTET -> {
                val avsluttet = row.stringOrNull("avsluttet")?.let {
                    AvsluttetKlageJson.fromJsonString(it)
                } ?: throw IllegalStateException("Klage med id $id er avsluttet og har ikke noen avsluttet-json")
                return AvsluttetKlage(
                    id = id,
                    saksbehandler = saksbehandler,
                    opprettet = opprettet,
                    sakstype = sakstype,
                    sakId = sakId,
                    saksnummer = saksnummer,
                    fnr = fnr,
                    journalpostId = journalpostId,
                    oppgaveId = oppgaveId,
                    datoKlageMottatt = datoKlageMottatt,
                    begrunnelse = avsluttet.begrunnelse,
                    avsluttetTidspunkt = avsluttet.tidspunktAvsluttet,
                    infotrygdSakId = infotrygdSakId,
                )
            }
        }

        return klage
    }

    private enum class Svarord {
        JA,
        NEI_MEN_SKAL_VURDERES,
        NEI,
        ;

        companion object {
            fun FormkravTilKlage.Svarord.tilDatabaseType(): String {
                return when (this) {
                    FormkravTilKlage.Svarord.JA -> JA
                    FormkravTilKlage.Svarord.NEI_MEN_SKAL_VURDERES -> NEI_MEN_SKAL_VURDERES
                    FormkravTilKlage.Svarord.NEI -> NEI
                }.toString()
            }
        }
    }

    internal enum class Tilstand(val verdi: String) {
        OPPRETTET("opprettet"),

        VILKÅRSVURDERT_PÅBEGYNT("vilkårsvurdert_påbegynt"),
        VILKÅRSVURDERT_UTFYLT_TIL_VURDERING("vilkårsvurdert_utfylt_til_vurdering"),
        VILKÅRSVURDERT_UTFYLT_AVVIST("vilkårsvurdert_utfylt_avvist"),
        VILKÅRSVURDERT_BEKREFTET_TIL_VURDERING("vilkårsvurdert_bekreftet_til_vurdering"),
        VILKÅRSVURDERT_BEKREFTET_AVVIST("vilkårsvurdert_bekreftet_avvist"),

        VURDERT_PÅBEGYNT("vurdert_påbegynt"),
        VURDERT_UTFYLT("vurdert_utfylt"),
        VURDERT_BEKREFTET("vurdert_bekreftet"),

        AVVIST("avvist"),

        TIL_ATTESTERING_TIL_VURDERING("til_attestering_til_vurdering"),
        TIL_ATTESTERING_AVVIST("til_attestering_avvist"),

        OVERSENDT("oversendt"),
        OMGJORT("omgjort"),
        IVERKSATT_AVVIST("iverksatt_avvist"),
        AVSLUTTET("avsluttet"),
        ;

        companion object {
            fun Klage.databasetype(): String {
                return when (this) {
                    is OpprettetKlage -> OPPRETTET

                    is VilkårsvurdertKlage.Påbegynt -> VILKÅRSVURDERT_PÅBEGYNT
                    is VilkårsvurdertKlage.Utfylt.TilVurdering -> VILKÅRSVURDERT_UTFYLT_TIL_VURDERING
                    is VilkårsvurdertKlage.Utfylt.Avvist -> VILKÅRSVURDERT_UTFYLT_AVVIST
                    is VilkårsvurdertKlage.Bekreftet.TilVurdering -> VILKÅRSVURDERT_BEKREFTET_TIL_VURDERING
                    is VilkårsvurdertKlage.Bekreftet.Avvist -> VILKÅRSVURDERT_BEKREFTET_AVVIST

                    is VurdertKlage.Påbegynt -> VURDERT_PÅBEGYNT
                    is VurdertKlage.UtfyltTilOversending -> VURDERT_UTFYLT
                    is VurdertKlage.UtfyltBehandlesIVedtaksinstans -> VURDERT_UTFYLT
                    is VurdertKlage.BekreftetBehandlesIVedtaksinstans -> VURDERT_BEKREFTET
                    is VurdertKlage.BekreftetTilOversending -> VURDERT_BEKREFTET

                    is AvvistKlage -> AVVIST

                    is KlageTilAttestering.Vurdert -> TIL_ATTESTERING_TIL_VURDERING
                    is KlageTilAttestering.Avvist -> TIL_ATTESTERING_AVVIST

                    is OversendtKlage -> OVERSENDT
                    is IverksattAvvistKlage -> IVERKSATT_AVVIST
                    is AvsluttetKlage -> AVSLUTTET
                    is FerdigstiltOmgjortKlage -> OMGJORT
                }.toString()
            }

            fun fromString(value: String): Tilstand {
                return entries.find { it.verdi == value }
                    ?: throw IllegalStateException("Ukjent tilstand i klage-tabellen: $value")
            }
        }

        override fun toString() = verdi
    }

    /**
     * Databasenversjonen av [VurderingerTilKlage]
     *
     * Merk at man kan ha valgt utfall, uten å ha fylt inn innholdet. Selve kravene til utfylling styres av domenet vha. feltet 'type' (tilstand) i tabellen klage.
     */
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type",
    )
    @JsonSubTypes(
        JsonSubTypes.Type(
            value = VedtaksvurderingJson.Omgjør::class,
            name = "Omgjør",
        ),
        JsonSubTypes.Type(
            value = VedtaksvurderingJson.DelvisOmgjøringEgenVedtaksinstans::class,
            name = "DelvisOmgjøringEgenVedtaksinstans",
        ),
        JsonSubTypes.Type(
            value = VedtaksvurderingJson.Oppretthold::class,
            name = "Oppretthold",
        ),
        JsonSubTypes.Type(
            value = VedtaksvurderingJson.DelvisOmgjøringKa::class,
            name = "DelvisOmgjøringKA",
        ),
    )
    private sealed interface VedtaksvurderingJson {
        fun toDomain(): VurderingerTilKlage.Vedtaksvurdering
        data class Omgjør(val årsak: String?, val begrunnelse: String?) : VedtaksvurderingJson {
            override fun toDomain(): VurderingerTilKlage.Vedtaksvurdering {
                return VurderingerTilKlage.Vedtaksvurdering.createOmgjør(
                    årsak = årsak?.let { VurderingerTilKlage.Vedtaksvurdering.Årsak.toDomain(it) },
                    begrunnelse = begrunnelse,
                    erDelvisOmgjøring = false,
                )
            }
        }
        data class DelvisOmgjøringEgenVedtaksinstans(val årsak: String?, val begrunnelse: String?) : VedtaksvurderingJson {
            override fun toDomain(): VurderingerTilKlage.Vedtaksvurdering {
                return VurderingerTilKlage.Vedtaksvurdering.createOmgjør(
                    årsak = årsak?.let { VurderingerTilKlage.Vedtaksvurdering.Årsak.toDomain(it) },
                    begrunnelse = begrunnelse,
                    erDelvisOmgjøring = true,
                )
            }
        }

        sealed interface OversendtKa {
            enum class Hjemmel(val verdi: String) {
                SU_PARAGRAF_3("su_paragraf_3"),
                SU_PARAGRAF_4("su_paragraf_4"),
                SU_PARAGRAF_5("su_paragraf_5"),
                SU_PARAGRAF_6("su_paragraf_6"),
                SU_PARAGRAF_7("su_paragraf_7"),
                SU_PARAGRAF_8("su_paragraf_8"),
                SU_PARAGRAF_9("su_paragraf_9"),
                SU_PARAGRAF_10("su_paragraf_10"),
                SU_PARAGRAF_11("su_paragraf_11"),
                SU_PARAGRAF_12("su_paragraf_12"),
                SU_PARAGRAF_13("su_paragraf_13"),
                SU_PARAGRAF_17("su_paragraf_17"),
                SU_PARAGRAF_18("su_paragraf_18"),
                SU_PARAGRAF_21("su_paragraf_21"),
                SU_PARAGRAF_22("su_paragraf_22"),
                FVL_PARAGRAF_12("fvl_paragraf_12"),
                FVL_PARAGRAF_28("fvl_paragraf_28"),
                FVL_PARAGRAF_29("fvl_paragraf_29"),
                FVL_PARAGRAF_31("fvl_paragraf_31"),
                FVL_PARAGRAF_32("fvl_paragraf_32"),
                ;

                fun toDomain(): behandling.klage.domain.Hjemmel {
                    return when (this) {
                        SU_PARAGRAF_3 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_3
                        SU_PARAGRAF_4 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_4
                        SU_PARAGRAF_5 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_5
                        SU_PARAGRAF_6 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_6
                        SU_PARAGRAF_7 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_7
                        SU_PARAGRAF_8 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_8
                        SU_PARAGRAF_9 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_9
                        SU_PARAGRAF_10 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_10
                        SU_PARAGRAF_11 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_11
                        SU_PARAGRAF_12 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_12
                        SU_PARAGRAF_13 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_13
                        SU_PARAGRAF_17 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_17
                        SU_PARAGRAF_18 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_18
                        SU_PARAGRAF_21 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_21
                        SU_PARAGRAF_22 -> behandling.klage.domain.Hjemmel.SU_PARAGRAF_22
                        FVL_PARAGRAF_12 -> behandling.klage.domain.Hjemmel.FVL_PARAGRAF_12
                        FVL_PARAGRAF_28 -> behandling.klage.domain.Hjemmel.FVL_PARAGRAF_28
                        FVL_PARAGRAF_29 -> behandling.klage.domain.Hjemmel.FVL_PARAGRAF_29
                        FVL_PARAGRAF_31 -> behandling.klage.domain.Hjemmel.FVL_PARAGRAF_31
                        FVL_PARAGRAF_32 -> behandling.klage.domain.Hjemmel.FVL_PARAGRAF_32
                    }
                }

                companion object {
                    fun Klagehjemler.toDatabasetype(): List<String> {
                        return this.map { hjemmel ->
                            when (hjemmel) {
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_3 -> SU_PARAGRAF_3
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_4 -> SU_PARAGRAF_4
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_5 -> SU_PARAGRAF_5
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_6 -> SU_PARAGRAF_6
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_7 -> SU_PARAGRAF_7
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_8 -> SU_PARAGRAF_8
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_9 -> SU_PARAGRAF_9
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_10 -> SU_PARAGRAF_10
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_11 -> SU_PARAGRAF_11
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_12 -> SU_PARAGRAF_12
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_13 -> SU_PARAGRAF_13
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_17 -> SU_PARAGRAF_17
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_18 -> SU_PARAGRAF_18
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_21 -> SU_PARAGRAF_21
                                behandling.klage.domain.Hjemmel.SU_PARAGRAF_22 -> SU_PARAGRAF_22
                                behandling.klage.domain.Hjemmel.FVL_PARAGRAF_12 -> FVL_PARAGRAF_12
                                behandling.klage.domain.Hjemmel.FVL_PARAGRAF_28 -> FVL_PARAGRAF_28
                                behandling.klage.domain.Hjemmel.FVL_PARAGRAF_29 -> FVL_PARAGRAF_29
                                behandling.klage.domain.Hjemmel.FVL_PARAGRAF_31 -> FVL_PARAGRAF_31
                                behandling.klage.domain.Hjemmel.FVL_PARAGRAF_32 -> FVL_PARAGRAF_32
                            }.toString()
                        }
                    }

                    fun fromString(value: String): Hjemmel {
                        return entries.find { it.verdi == value }
                            ?: throw IllegalStateException("Ukjent omgjøringsutfall i klage-tabellen: $value")
                    }
                }

                override fun toString() = verdi
            }
        }
        data class DelvisOmgjøringKa(val hjemler: List<String>, val klagenotat: String?) :
            VedtaksvurderingJson,
            OversendtKa {
            override fun toDomain(): VurderingerTilKlage.Vedtaksvurdering {
                return VurderingerTilKlage.Vedtaksvurdering.createDelvisEllerOpprettholdelse(
                    hjemler = hjemler.map { OversendtKa.Hjemmel.fromString(it).toDomain() },
                    klagenotat = klagenotat,
                    erOppretthold = false,
                ).getOrElse { throw IllegalStateException("Mangler DelvisOmgjøringKa for klage") }
            }
        }

        data class Oppretthold(val hjemler: List<String>, val klagenotat: String?) :
            VedtaksvurderingJson,
            OversendtKa {

            override fun toDomain(): VurderingerTilKlage.Vedtaksvurdering {
                return VurderingerTilKlage.Vedtaksvurdering.createDelvisEllerOpprettholdelse(
                    hjemler = hjemler.map { OversendtKa.Hjemmel.fromString(it).toDomain() },
                    klagenotat = klagenotat,
                    erOppretthold = true,
                ).getOrElse { throw IllegalStateException("Mangler Oppretthold for klage") }
            }
        }

        companion object {
            fun VurderingerTilKlage.Vedtaksvurdering.toJson(): String {
                return when (this) {
                    is VurderingerTilKlage.Vedtaksvurdering.Påbegynt.Omgjør -> Omgjør(
                        årsak = årsak?.name,
                        begrunnelse = begrunnelse,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Påbegynt.DelvisOmgjøringEgenVedtaksinstans -> DelvisOmgjøringEgenVedtaksinstans(
                        årsak = årsak?.name,
                        begrunnelse = begrunnelse,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Påbegynt.Oppretthold -> Oppretthold(
                        hjemler = hjemler.toDatabasetype(),
                        klagenotat = klagenotat,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Påbegynt.DelvisOmgjøringKA -> DelvisOmgjøringKa(
                        hjemler = hjemler.toDatabasetype(),
                        klagenotat = klagenotat,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Utfylt.Omgjør -> Omgjør(
                        årsak = årsak.name,
                        begrunnelse = begrunnelse,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Utfylt.DelvisOmgjøringEgenVedtaksinstans -> DelvisOmgjøringEgenVedtaksinstans(
                        årsak = årsak.name,
                        begrunnelse = begrunnelse,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Utfylt.Oppretthold -> Oppretthold(
                        hjemler = hjemler.toDatabasetype(),
                        klagenotat = klagenotat,
                    )
                    is VurderingerTilKlage.Vedtaksvurdering.Utfylt.DelvisOmgjøringKa -> DelvisOmgjøringKa(
                        hjemler = hjemler.toDatabasetype(),
                        klagenotat = klagenotat,
                    )
                }.let {
                    serialize(it)
                }
            }
        }
    }
}
