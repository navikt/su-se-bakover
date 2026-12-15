package satser.domain

import arrow.core.getOrElse
import no.nav.su.se.bakover.common.tid.periode.Periode

data class Satsoversikt(
    val perioder: List<Satsperiode>,
) {
    data class Satsperiode(
        val periode: Periode,
        val kategori: Satskategori,
        val satsBeløp: Int,
        val satsGrunn: String,
    )
}

fun List<Satsoversikt.Satsperiode>.slåSammenLikePerioder(): List<Satsoversikt.Satsperiode> {
    return fold(mutableListOf()) { acc, satsperiode ->
        if (acc.isEmpty()) {
            acc.add(satsperiode)
        } else if (acc.last().tilstøterOgErLik(satsperiode)) {
            val last = acc.removeLast()
            acc.add(last.slåSammen(satsperiode))
        } else {
            acc.add(satsperiode)
        }
        acc
    }
}

private fun Satsoversikt.Satsperiode.slåSammen(other: Satsoversikt.Satsperiode): Satsoversikt.Satsperiode {
    if (!tilstøterOgErLik(other)) throw IllegalArgumentException()
    val nyPeriode = periode.slåSammen(other.periode).getOrElse { throw IllegalArgumentException() }
    return Satsoversikt.Satsperiode(
        periode = nyPeriode,
        kategori = kategori,
        satsBeløp = satsBeløp,
        satsGrunn = satsGrunn,
    )
}

private fun Satsoversikt.Satsperiode.tilstøterOgErLik(other: Satsoversikt.Satsperiode): Boolean {
    return periode.tilstøter(other.periode) &&
        kategori == other.kategori &&
        satsBeløp == other.satsBeløp &&
        satsGrunn == other.satsGrunn
}
