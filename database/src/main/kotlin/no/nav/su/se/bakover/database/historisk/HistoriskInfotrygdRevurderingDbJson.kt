package no.nav.su.se.bakover.database.historisk

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import no.nav.su.se.bakover.common.deserialize
import no.nav.su.se.bakover.common.domain.regelspesifisering.Regelspesifisering
import no.nav.su.se.bakover.common.domain.regelspesifisering.Regelspesifiseringer
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskStønadId
import no.nav.su.se.bakover.domain.historisk.aldersvedtak.HistoriskVedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdAttestering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdBeregning
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdForhåndsvarsel
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingOversiktsrad.Beregningsutfall
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsbosituasjon
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingsvedtakId
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdVedtaksoppsummering
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskVedtakSomRevurderes
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskeVedtakSomRevurderesMånedsvis
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.FradragForMåned
import vilkår.inntekt.domain.grunnlag.FradragTilhører
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

internal data class HistoriskeVedtakSomRevurderesMånedsvisDbJson(
    val måneder: List<MånedDbJson>,
) {
    data class MånedDbJson(
        val måned: String,
        val type: String,
        val vedtakId: String,
    )

    fun toDomain(): HistoriskeVedtakSomRevurderesMånedsvis =
        måneder.associateTo(linkedMapOf()) {
            val måned = Måned.fra(YearMonth.parse(it.måned))
            val vedtak = when (it.type) {
                "ORIGINALT_INFOTRYGD_VEDTAK" ->
                    HistoriskVedtakSomRevurderes.OriginaltInfotrygdVedtak(HistoriskVedtakId(it.vedtakId.toLong()))
                "HISTORISK_REVURDERINGSVEDTAK" ->
                    HistoriskVedtakSomRevurderes.HistoriskRevurderingsvedtak(
                        HistoriskInfotrygdRevurderingsvedtakId(UUID.fromString(it.vedtakId)),
                    )
                else -> error("Ukjent type historisk vedtak som revurderes: ${it.type}")
            }
            måned to vedtak
        }.let(::HistoriskeVedtakSomRevurderesMånedsvis)

    fun serialize(): String = serialize(this)

    companion object {
        fun fromDomain(value: HistoriskeVedtakSomRevurderesMånedsvis) =
            HistoriskeVedtakSomRevurderesMånedsvisDbJson(
                måneder = value.map { (måned, vedtak) ->
                    when (vedtak) {
                        is HistoriskVedtakSomRevurderes.OriginaltInfotrygdVedtak ->
                            MånedDbJson(måned.toString(), "ORIGINALT_INFOTRYGD_VEDTAK", vedtak.vedtakId.value.toString())
                        is HistoriskVedtakSomRevurderes.HistoriskRevurderingsvedtak ->
                            MånedDbJson(måned.toString(), "HISTORISK_REVURDERINGSVEDTAK", vedtak.vedtakId.value.toString())
                    }
                },
            )

        fun deserialize(value: String): HistoriskeVedtakSomRevurderesMånedsvis =
            deserialize<HistoriskeVedtakSomRevurderesMånedsvisDbJson>(value).toDomain()
    }
}

internal data class FradragForMånedDbJson(
    val kategori: String,
    val beskrivelse: String?,
    val månedsbeløp: Double,
    val tilhører: String,
    val utenlandskInntekt: UtenlandskInntektDbJson?,
) {
    fun toDomain(måned: Måned): FradragForMåned = FradragForMåned(
        fradragstype = Fradragstype.from(Fradragstype.Kategori.valueOf(kategori), beskrivelse),
        månedsbeløp = månedsbeløp,
        måned = måned,
        utenlandskInntekt = utenlandskInntekt?.toDomain(),
        tilhører = FradragTilhører.valueOf(tilhører),
    )
}

private fun FradragForMåned.toDbJson() = FradragForMånedDbJson(
    kategori = fradragstype.kategori.name,
    beskrivelse = (fradragstype as? Fradragstype.Annet)?.beskrivelse,
    månedsbeløp = månedsbeløp,
    tilhører = tilhører.name,
    utenlandskInntekt = utenlandskInntekt?.let {
        UtenlandskInntektDbJson(it.beløpIUtenlandskValuta, it.valuta, it.kurs)
    },
)

internal data class UtenlandskInntektDbJson(
    val beløpIUtenlandskValuta: Int,
    val valuta: String,
    val kurs: Double,
) {
    fun toDomain(): UtenlandskInntekt = UtenlandskInntekt.create(beløpIUtenlandskValuta, valuta, kurs)
}

internal data class HistoriskInfotrygdBeregningDbJson(
    val månedsresultater: List<HistoriskInfotrygdRevurdertMånedsresultatDbJson>,
) {
    fun toDomain(): HistoriskInfotrygdBeregning = HistoriskInfotrygdBeregning(
        månedsresultater = månedsresultater.associate { resultat ->
            val domain = resultat.toDomain()
            domain.måned to domain
        },
    )

    fun tilVedtaksoppsummering() = månedsresultater
        .map { it.tilVedtaksoppsummering() }
        .sortedBy { it.måned }

    fun serialize(): String = serialize(this)

    companion object {
        fun fromDomain(value: HistoriskInfotrygdBeregning): HistoriskInfotrygdBeregningDbJson =
            HistoriskInfotrygdBeregningDbJson(
                månedsresultater = value.månedsresultater.values.map { it.toDbJson() },
            )

        fun deserialize(value: String): HistoriskInfotrygdBeregning =
            deserialize<HistoriskInfotrygdBeregningDbJson>(value).toDomain()
    }
}

@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class HistoriskInfotrygdRevurdertMånedsresultatDbJson(
    val type: String,
    val måned: String,
    val opprinneligStønadId: Long,
    val opprinneligVedtakId: Long,
    val oppdragId: String?,
    val bosituasjon: String?,
    val sats: BigDecimal?,
    val fradrag: List<FradragForMånedDbJson>?,
    val benyttetRegel: Regelspesifisering,
    val opphørsgrunn: String? = null,
    val manueltOpphør: Boolean? = null,
    val epsFribeløp: BigDecimal? = null,
) {
    private val domenemåned get() = Måned.fra(YearMonth.parse(måned))
    private val beregningsutfall get() = Beregningsutfall.valueOf(type)
    private val domenebosituasjon get() = bosituasjon?.let(HistoriskInfotrygdRevurderingsbosituasjon::valueOf)
    private val domeneopphørsgrunn get() = opphørsgrunn?.let(Opphørsgrunn::valueOf)

    private fun fradragFor(måned: Måned) = fradrag?.map { it.toDomain(måned) }

    fun tilVedtaksoppsummering(): HistoriskInfotrygdVedtaksoppsummering.Månedsresultat {
        val måned = domenemåned
        val resultat = beregningsutfall
        val vedtattStønad = when (resultat) {
            Beregningsutfall.YTELSE -> (benyttetRegel as? Regelspesifisering.Beregning)
                ?.takeIf { it.kode == Regelspesifiseringer.REGEL_HISTORISK_INFOTRYGD_YTELSE.kode }
                ?.verdi
                ?.toBigDecimalOrNull()
            Beregningsutfall.OPPHØR -> BigDecimal.ZERO
        }
        return HistoriskInfotrygdVedtaksoppsummering.Månedsresultat(
            måned = måned,
            resultat = resultat,
            bosituasjon = domenebosituasjon,
            sats = sats,
            fradrag = fradragFor(måned),
            vedtattStønad = vedtattStønad,
            opphørsgrunn = domeneopphørsgrunn,
        )
    }

    fun toDomain(): HistoriskInfotrygdRevurdertMånedsresultat {
        val måned = domenemåned
        val bosituasjon = requireNotNull(domenebosituasjon)
        return when (beregningsutfall) {
            Beregningsutfall.YTELSE -> HistoriskInfotrygdRevurdertMånedsresultat.Ytelse(
                måned = måned,
                opprinneligStønadId = HistoriskStønadId(opprinneligStønadId),
                opprinneligVedtakId = HistoriskVedtakId(opprinneligVedtakId),
                oppdragId = oppdragId,
                bosituasjon = bosituasjon,
                sats = requireNotNull(sats),
                epsFribeløp = epsFribeløp
                    ?: bosituasjon.standardFribeløpForEldreResultat(requireNotNull(sats)),
                fradrag = requireNotNull(fradragFor(måned)),
                benyttetRegel = benyttetRegel,
            )
            Beregningsutfall.OPPHØR -> HistoriskInfotrygdRevurdertMånedsresultat.Opphør(
                måned = måned,
                opprinneligStønadId = HistoriskStønadId(opprinneligStønadId),
                opprinneligVedtakId = HistoriskVedtakId(opprinneligVedtakId),
                oppdragId = oppdragId,
                bosituasjon = bosituasjon,
                sats = requireNotNull(sats),
                epsFribeløp = epsFribeløp
                    ?: bosituasjon.standardFribeløpForEldreResultat(requireNotNull(sats)),
                fradrag = requireNotNull(fradragFor(måned)),
                opphørsgrunn = requireNotNull(domeneopphørsgrunn),
                manueltOpphør = requireNotNull(manueltOpphør),
                benyttetRegel = benyttetRegel,
            )
        }
    }
}

private fun HistoriskInfotrygdRevurderingsbosituasjon.standardFribeløpForEldreResultat(
    sats: BigDecimal,
): BigDecimal = when (this) {
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_OVER_67 -> sats
    HistoriskInfotrygdRevurderingsbosituasjon.EPS_UNDER_67_UFØR_FLYKTNING ->
        error("EPS-fribeløp må være lagret for bosituasjonen $this")
    else -> BigDecimal.ZERO
}

private fun HistoriskInfotrygdRevurdertMånedsresultat.toDbJson() = when (this) {
    is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse ->
        HistoriskInfotrygdRevurdertMånedsresultatDbJson(
            type = "YTELSE",
            måned = måned.toString(),
            opprinneligStønadId = opprinneligStønadId.value,
            opprinneligVedtakId = opprinneligVedtakId.value,
            oppdragId = oppdragId,
            bosituasjon = bosituasjon.name,
            sats = sats,
            fradrag = fradrag.map(FradragForMåned::toDbJson),
            benyttetRegel = benyttetRegel,
            epsFribeløp = epsFribeløp,
        )
    is HistoriskInfotrygdRevurdertMånedsresultat.Opphør ->
        HistoriskInfotrygdRevurdertMånedsresultatDbJson(
            type = "OPPHØR",
            måned = måned.toString(),
            opprinneligStønadId = opprinneligStønadId.value,
            opprinneligVedtakId = opprinneligVedtakId.value,
            oppdragId = oppdragId,
            bosituasjon = bosituasjon.name,
            sats = sats,
            fradrag = fradrag.map(FradragForMåned::toDbJson),
            opphørsgrunn = opphørsgrunn.name,
            manueltOpphør = manueltOpphør,
            benyttetRegel = benyttetRegel,
            epsFribeløp = epsFribeløp,
        )
}

internal data class HistoriskInfotrygdAttesteringDbJson(
    val type: String,
    val attestant: String,
    val begrunnelse: String,
    val tidspunkt: String,
) {
    fun toDomain(): HistoriskInfotrygdAttestering = when (type) {
        "GODKJENT" -> HistoriskInfotrygdAttestering.Godkjent(
            attestant = NavIdentBruker.Attestant(attestant),
            tidspunkt = Tidspunkt.parse(tidspunkt),
        )
        "UNDERKJENT" -> HistoriskInfotrygdAttestering.Underkjent(
            attestant = NavIdentBruker.Attestant(attestant),
            begrunnelse = begrunnelse,
            tidspunkt = Tidspunkt.parse(tidspunkt),
        )
        else -> error("Ukjent historisk attestering: $type")
    }
}

internal fun List<HistoriskInfotrygdAttestering>.serializeAttesteringer(): String = map {
    when (it) {
        is HistoriskInfotrygdAttestering.Godkjent -> HistoriskInfotrygdAttesteringDbJson(
            type = "GODKJENT",
            attestant = it.attestant.navIdent,
            begrunnelse = "",
            tidspunkt = it.tidspunkt.toString(),
        )
        is HistoriskInfotrygdAttestering.Underkjent -> HistoriskInfotrygdAttesteringDbJson(
            type = "UNDERKJENT",
            attestant = it.attestant.navIdent,
            begrunnelse = it.begrunnelse,
            tidspunkt = it.tidspunkt.toString(),
        )
    }
}.let(::serialize)

internal fun String.deserializeAttesteringer(): List<HistoriskInfotrygdAttestering> =
    deserialize<List<HistoriskInfotrygdAttesteringDbJson>>(this).map { it.toDomain() }

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class HistoriskInfotrygdForhåndsvarselDbJson(
    val type: String,
    val fritekst: String? = null,
    val navIdent: String? = null,
    val tidspunkt: String? = null,
    val utdatert: Boolean = false,
) {
    fun toDomain(): HistoriskInfotrygdForhåndsvarsel = when (type) {
        "IKKE_VALGT" -> HistoriskInfotrygdForhåndsvarsel.IkkeValgt
        "IKKE_SENDT" -> HistoriskInfotrygdForhåndsvarsel.IkkeSendt(
            vurdertAv = NavIdentBruker.Saksbehandler(requireNotNull(navIdent)),
            vurdert = Tidspunkt.parse(requireNotNull(tidspunkt)),
            utdatert = utdatert,
        )
        "SENDT" -> HistoriskInfotrygdForhåndsvarsel.Sendt(
            fritekst = requireNotNull(fritekst),
            sendtAv = NavIdentBruker.Saksbehandler(requireNotNull(navIdent)),
            sendt = Tidspunkt.parse(requireNotNull(tidspunkt)),
            utdatert = utdatert,
        )
        else -> error("Ukjent historisk forhåndsvarsel: $type")
    }
}

internal fun HistoriskInfotrygdForhåndsvarsel.serializeForhåndsvarsel(): String = when (this) {
    HistoriskInfotrygdForhåndsvarsel.IkkeValgt ->
        HistoriskInfotrygdForhåndsvarselDbJson(type = "IKKE_VALGT")
    is HistoriskInfotrygdForhåndsvarsel.IkkeSendt ->
        HistoriskInfotrygdForhåndsvarselDbJson(
            type = "IKKE_SENDT",
            navIdent = vurdertAv.navIdent,
            tidspunkt = vurdert.toString(),
            utdatert = utdatert,
        )
    is HistoriskInfotrygdForhåndsvarsel.Sendt ->
        HistoriskInfotrygdForhåndsvarselDbJson(
            type = "SENDT",
            fritekst = fritekst,
            navIdent = sendtAv.navIdent,
            tidspunkt = sendt.toString(),
            utdatert = utdatert,
        )
}.let(::serialize)

internal fun String.deserializeForhåndsvarsel(): HistoriskInfotrygdForhåndsvarsel =
    deserialize<HistoriskInfotrygdForhåndsvarselDbJson>(this).toDomain()
