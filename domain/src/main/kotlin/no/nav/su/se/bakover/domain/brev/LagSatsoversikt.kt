package no.nav.su.se.bakover.domain.brev

import beregning.domain.utledBeregningsstrategi
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import satser.domain.SatsFactory
import satser.domain.Satsoversikt
import satser.domain.slåSammenLikePerioder
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import vilkår.bosituasjon.domain.grunnlag.fullstendigOrThrow
import kotlin.collections.map
import kotlin.collections.sortedBy

// TODO erstatt med Beregning.lagSatsoversikt
object LagSatsoversikt {
    fun lagSatsoversikt(bosituasjoner: List<Bosituasjon>, satsFactory: SatsFactory, sakstype: Sakstype): Satsoversikt {
        return bosituasjoner
            .map { it.fullstendigOrThrow() }
            .flatMap { bosituasjon ->
                bosituasjon.periode.måneder()
                    .map { måned -> måned to bosituasjon }
                    .map { (måned, bosituasjon) ->
                        val (strategi, sats) = bosituasjon.utledBeregningsstrategi(satsFactory, sakstype)
                            .let { it to it.beregn(måned) }
                        Satsoversikt.Satsperiode(
                            periode = måned,
                            kategori = sats.satskategori,
                            satsBeløp = sats.satsForMånedAvrundet,
                            satsGrunn = strategi.satsgrunn().toString(),
                        )
                    }
            }.let {
                Satsoversikt(
                    it.slåSammenLikePerioder()
                        .sortedBy { it.periode.fraOgMed },
                )
            }
    }
}
