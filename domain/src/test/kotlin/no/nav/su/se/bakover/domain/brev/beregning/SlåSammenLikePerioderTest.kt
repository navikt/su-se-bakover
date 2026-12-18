package no.nav.su.se.bakover.domain.brev.beregning

import dokument.domain.generer.bygger.SatsperiodeBrev
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.common.tid.periode.februar
import no.nav.su.se.bakover.common.tid.periode.januar
import no.nav.su.se.bakover.common.tid.periode.mars
import org.junit.jupiter.api.Test
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import satser.domain.historisk.HistoriskInfotrygdSatskategori

internal class SlåSammenLikePerioderTest {

    private fun satsperiode(
        periode: Periode,
        historiskSatkategori: HistoriskInfotrygdSatskategori? = HistoriskInfotrygdSatskategori.EU,
    ) = SatsperiodeBrev(
        periode = periode,
        kategori = Satskategori.HØY,
        satsBeløp = 20000,
        satsGrunn = Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67,
        historiskSatkategori = historiskSatkategori,
    )

    @Test
    fun `beholder historisk satskategori når like perioder slås sammen`() {
        listOf(
            satsperiode(januar(2021)),
            satsperiode(februar(2021)),
        ).slåSammenLikePerioder() shouldBe listOf(
            satsperiode(Periode.create(januar(2021).fraOgMed, februar(2021).tilOgMed)),
        )
    }

    @Test
    fun `slår ikke sammen perioder med ulik historisk satskategori`() {
        val perioder = listOf(
            satsperiode(januar(2021), historiskSatkategori = HistoriskInfotrygdSatskategori.EU),
            satsperiode(februar(2021), historiskSatkategori = HistoriskInfotrygdSatskategori.EN),
            satsperiode(mars(2021), historiskSatkategori = null),
        )

        perioder.slåSammenLikePerioder() shouldBe perioder
    }
}
