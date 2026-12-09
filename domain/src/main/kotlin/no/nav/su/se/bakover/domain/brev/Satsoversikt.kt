package no.nav.su.se.bakover.domain.brev

import arrow.core.getOrElse
import beregning.domain.utledBeregningsstrategi
import dokument.domain.generer.bygger.BrevPeriode
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.toBrevDato
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.revurdering.Revurdering
import no.nav.su.se.bakover.domain.søknadsbehandling.Søknadsbehandling
import satser.domain.SatsFactory
import satser.domain.Satskategori
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import vilkår.bosituasjon.domain.grunnlag.fullstendigOrThrow
import java.time.LocalDate

data class Satsoversikt(
    val perioder: List<Satsperiode>,
) {
    data class Satsperiode(
        val fraOgMed: LocalDate,
        val tilOgMed: LocalDate,
        val sats: String,
        val satsBeløp: Int,
        val satsGrunn: String,
    ) {
        private val periode = Periode.create(
            fraOgMed = fraOgMed,
            tilOgMed = tilOgMed,
        )

        fun tilstøterOgErLik(other: Satsperiode): Boolean {
            return periode.tilstøter(other.periode) &&
                sats == other.sats &&
                satsBeløp == other.satsBeløp &&
                satsGrunn == other.satsGrunn
        }

        fun slåSammen(other: Satsperiode): Satsperiode {
            if (!tilstøterOgErLik(other)) throw IllegalArgumentException()
            val nyPeriode = periode.slåSammen(other.periode).getOrElse { throw IllegalArgumentException() }
            return Satsperiode(
                fraOgMed = nyPeriode.fraOgMed,
                tilOgMed = nyPeriode.tilOgMed,
                sats = sats,
                satsBeløp = satsBeløp,
                satsGrunn = satsGrunn,
            )
        }
    }

    companion object {
        fun fra(søknadsbehandling: Søknadsbehandling, satsFactory: SatsFactory): Satsoversikt {
            return fra(søknadsbehandling.grunnlagsdata.bosituasjon, satsFactory, søknadsbehandling.sakstype)
        }

        fun fra(revurdering: Revurdering, satsFactory: SatsFactory): Satsoversikt {
            return fra(revurdering.grunnlagsdata.bosituasjon, satsFactory, revurdering.sakstype)
        }

        fun fra(bosituasjoner: List<Bosituasjon>, satsFactory: SatsFactory, sakstype: Sakstype): Satsoversikt {
            return bosituasjoner
                .map { it.fullstendigOrThrow() }
                .flatMap { bosituasjon ->
                    bosituasjon.periode.måneder()
                        .map { måned -> måned to bosituasjon }
                        .map { (måned, bosituasjon) ->
                            val (strategi, sats) = bosituasjon.utledBeregningsstrategi(satsFactory, sakstype)
                                .let { it to it.beregn(måned) }
                            Satsperiode(
                                fraOgMed = måned.fraOgMed,
                                tilOgMed = måned.tilOgMed,
                                sats = sats.satskategori.toJsonstring(),
                                satsBeløp = sats.satsForMånedAvrundet,
                                satsGrunn = strategi.satsgrunn().toString(),
                            )
                        }
                }.let {
                    Satsoversikt(
                        it.slåSammenLikePerioder()
                            .sortedBy { it.fraOgMed },
                    )
                }
        }

        private fun Satskategori.toJsonstring(): String {
            return when (this) {
                Satskategori.ORDINÆR -> "ordinær"
                Satskategori.HØY -> "høy"
            }
        }

        fun List<Satsperiode>.slåSammenLikePerioder(): List<Satsperiode> {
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
    }
}

fun Satsoversikt.toBrev() = SatsoversiktBrev(
    perioder = perioder.map {
        SatsoversiktBrev.Satsperiode(
            periode = BrevPeriode(it.fraOgMed.toBrevDato(), it.tilOgMed.toBrevDato()),
            sats = it.sats,
            satsBeløp = it.satsBeløp,
            satsGrunn = it.satsGrunn,
        )
    },
)
