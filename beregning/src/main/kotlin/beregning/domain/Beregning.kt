package beregning.domain

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.nonEmptyListOf
import arrow.core.right
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.PeriodisertInformasjon
import satser.domain.Satsgrunn
import satser.domain.Satsoversikt
import satser.domain.slåSammenLikePerioder
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import vilkår.bosituasjon.domain.grunnlag.fullstendigOrThrow
import vilkår.inntekt.domain.grunnlag.Fradrag
import java.util.UUID

interface Beregning : PeriodisertInformasjon {
    fun getId(): UUID
    fun getOpprettet(): Tidspunkt
    fun getMånedsberegninger(): List<Månedsberegning>
    fun getMånedsberegningerMedRegel(): List<BeregningForMånedRegelspesifisert>
    fun getFradrag(): List<Fradrag>
    fun getSumYtelse(): Int
    fun getSumFradrag(): Double
    fun getBegrunnelse(): String?

    /**
     * Sammenligner alle metodene  bortsett fra: getId(), getOpprettet() og getBegrunnelse().
     * Laget for å kalles fra sub-klassene sine `override fun equals(other: Any?): Boolean` metoder.
     */
    fun equals(other: Beregning?): Boolean {
        if (this === other) return true
        if (other == null) return false
        if (getMånedsberegninger() != other.getMånedsberegninger()) return false
        if (getFradrag() != other.getFradrag()) return false
        if (getSumYtelse() != other.getSumYtelse()) return false
        return true
    }

    /**
     * Det er ikke lov å ha default implementasjon i interfaces for Any.
     * Denne vil tvinge sub-klassene til å override.
     */
    override fun equals(other: Any?): Boolean
}

fun Beregning.harAlleMånederMerknadForAvslag(): Boolean {
    return finnMånederMedMerknadForAvslag()
        .getOrElse { return false }
        .count() == getMånedsberegninger().count()
}

fun Beregning.finnMånederMedMerknad(): Either<BeregningUtenMerknader, NonEmptyList<Pair<Månedsberegning, List<Merknad.Beregning>>>> {
    return getMånedsberegninger()
        .filterNot { it.getMerknader().isEmpty() }
        .ifEmpty { return BeregningUtenMerknader.left() }
        .map { nonEmptyListOf(it to it.getMerknader()) }
        .reduce { a, b -> a + b }
        .right()
}

data object BeregningUtenMerknader

fun Beregning.finnMånederMedMerknadForAvslag(): Either<IngenMerknaderForAvslag, NonEmptyList<Pair<Månedsberegning, Merknad.Beregning>>> {
    return finnMånederMedMerknad()
        .getOrElse { return IngenMerknaderForAvslag.left() }
        .map { (månedsberegning, _) ->
            månedsberegning.finnMerknadForAvslag()
                .mapLeft { IngenMerknaderForAvslag }
                .map { månedsberegning to it }
                .getOrElse { IngenMerknaderForAvslag }
        }
        .filterIsInstance<Pair<Månedsberegning, Merknad.Beregning>>()
        .ifEmpty { return IngenMerknaderForAvslag.left() }
        .map { nonEmptyListOf(it) }
        .reduce { a, b -> a + b }
        .right()
}

fun Beregning.finnFørsteMånedMedMerknadForAvslag(): Either<IngenMerknaderForAvslag, Pair<Månedsberegning, Merknad.Beregning>> {
    return finnMånederMedMerknadForAvslag()
        .getOrElse { return IngenMerknaderForAvslag.left() }
        .minByOrNull { (månedsberegning, _) -> månedsberegning.periode.fraOgMed }!!
        .right()
}

fun Beregning.lagSatsoversikt(bosituasjoner: List<Bosituasjon>): Satsoversikt {
    val beregningerPerMåned =
        SlåSammenEkvivalenteMånedsberegningerTilBeregningsperioder(getMånedsberegninger()).beregningsperioder.flatMap { beregningsperiode ->
            beregningsperiode.periode.måneder().map { it to beregningsperiode }
        }
    val bosituasjonerPerMåned = bosituasjoner.map { it.fullstendigOrThrow() }.flatMap { bosituasjon ->
        bosituasjon.periode.måneder().map { måned -> måned to bosituasjon }
    }.toMap()
    return beregningerPerMåned.map { (måned, beregningsperiode) ->
        val satskategori = beregningsperiode.getSats()
        val sats = beregningsperiode.getSatsbeløp()
        val satsgrunn = bosituasjonerPerMåned[måned]!!.toSatsgrunn() // TODO kan dette garanteres????
        Satsoversikt.Satsperiode(
            periode = måned,
            kategori = satskategori,
            satsBeløp = sats.toInt(), // TODO avrund..
            satsGrunn = satsgrunn.toString(),
        )
    }.let {
        Satsoversikt(
            it.slåSammenLikePerioder()
                .sortedBy { it.periode.fraOgMed },
        )
    }
}

fun Bosituasjon.toSatsgrunn() = when (this) {
    is Bosituasjon.Fullstendig.DelerBoligMedVoksneBarnEllerAnnenVoksen -> Satsgrunn.DELER_BOLIG_MED_VOKSNE_BARN_ELLER_ANNEN_VOKSEN
    is Bosituasjon.Fullstendig.EktefellePartnerSamboer.SektiSyvEllerEldre -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_67_ELLER_ELDRE
    is Bosituasjon.Fullstendig.EktefellePartnerSamboer.Under67.IkkeUførFlyktning -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67
    is Bosituasjon.Fullstendig.EktefellePartnerSamboer.Under67.UførFlyktning -> Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING
    is Bosituasjon.Fullstendig.Enslig -> Satsgrunn.ENSLIG
    is Bosituasjon.Ufullstendig.HarEps,
    is Bosituasjon.Ufullstendig.HarIkkeEps,
    -> fullstendigOrThrow()
}
