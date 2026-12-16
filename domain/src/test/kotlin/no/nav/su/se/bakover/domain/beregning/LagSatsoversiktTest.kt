package no.nav.su.se.bakover.domain.beregning

import arrow.core.nonEmptyListOf
import beregning.domain.Beregning
import beregning.domain.BeregningFactory
import beregning.domain.Beregningsgrunnlag
import beregning.domain.Beregningsperiode
import beregning.domain.utledBeregningsstrategi
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.april
import no.nav.su.se.bakover.common.domain.tid.desember
import no.nav.su.se.bakover.common.domain.tid.juni
import no.nav.su.se.bakover.common.domain.tid.mai
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.common.tid.periode.år
import no.nav.su.se.bakover.domain.brev.beregning.lagSatsoversikt
import no.nav.su.se.bakover.test.beregning
import no.nav.su.se.bakover.test.bosituasjongrunnlagEnslig
import no.nav.su.se.bakover.test.bosituasjongrunnlagEpsUførFlyktning
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.grunnlag.uføregrunnlagForventetInntekt0
import no.nav.su.se.bakover.test.satsFactoryTestPåDato
import org.junit.jupiter.api.Test
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon
import java.time.LocalDate

internal class LagSatsoversiktTest {
    private val satsFactory = satsFactoryTestPåDato(påDato = 21.mai(2021))

    @Test
    fun `tar høyde for endringer i sats og avrunder satsbeløp`() {
        val bosituasjon = bosituasjongrunnlagEnslig(periode = år(2021))
        beregning(
            periode = år(2021),
            bosituasjon = bosituasjon,
            satsFactory = satsFactory,
        ).lagSatsoversikt(listOf(bosituasjon)) shouldBe Satsoversikt(
            perioder = listOf(
                SatsperiodeBrev(
                    periode = Periode.create(LocalDate.of(2021, 1, 1), LocalDate.of(2021, 4, 30)),
                    kategori = Satskategori.HØY,
                    // 20945.8733 skal avrundes opp, ikke trunkeres
                    satsBeløp = 20946,
                    satsGrunn = Satsgrunn.ENSLIG,
                ),
                SatsperiodeBrev(
                    periode = Periode.create(LocalDate.of(2021, 5, 1), LocalDate.of(2021, 12, 31)),
                    kategori = Satskategori.HØY,
                    satsBeløp = 21989,
                    satsGrunn = Satsgrunn.ENSLIG,
                ),
            ),
        )
    }

    @Test
    fun `håndterer forskjellige bosituasjoner`() {
        val enslig = bosituasjongrunnlagEnslig(periode = Periode.create(1.april(2021), 31.mai(2021)))
        val eps = bosituasjongrunnlagEpsUførFlyktning(periode = Periode.create(1.juni(2021), 31.desember(2021)))

        beregningMedBosituasjoner(enslig, eps).lagSatsoversikt(listOf(enslig, eps)) shouldBe Satsoversikt(
            perioder = listOf(
                SatsperiodeBrev(
                    periode = Periode.create(LocalDate.of(2021, 4, 1), LocalDate.of(2021, 4, 30)),
                    kategori = Satskategori.HØY,
                    satsBeløp = 20946,
                    satsGrunn = Satsgrunn.ENSLIG,
                ),
                SatsperiodeBrev(
                    periode = Periode.create(LocalDate.of(2021, 5, 1), LocalDate.of(2021, 5, 31)),
                    kategori = Satskategori.HØY,
                    satsBeløp = 21989,
                    satsGrunn = Satsgrunn.ENSLIG,
                ),
                SatsperiodeBrev(
                    periode = Periode.create(LocalDate.of(2021, 6, 1), LocalDate.of(2021, 12, 31)),
                    kategori = Satskategori.ORDINÆR,
                    // 20215.81 skal avrundes opp, ikke trunkeres
                    satsBeløp = 20216,
                    satsGrunn = Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING,
                ),
            ),
        )
    }

    @Test
    fun `tar kun med måneder som finnes i beregningen når bosituasjon dekker en lengre periode`() {
        val bosituasjon = bosituasjongrunnlagEnslig(periode = år(2021))
        val beregningsperiode = Periode.create(1.juni(2021), 31.desember(2021))

        beregning(
            periode = beregningsperiode,
            bosituasjon = bosituasjongrunnlagEnslig(periode = beregningsperiode),
            satsFactory = satsFactory,
        ).lagSatsoversikt(listOf(bosituasjon)) shouldBe Satsoversikt(
            perioder = listOf(
                SatsperiodeBrev(
                    periode = beregningsperiode,
                    kategori = Satskategori.HØY,
                    satsBeløp = 21989,
                    satsGrunn = Satsgrunn.ENSLIG,
                ),
            ),
        )
    }

    @Test
    fun `kaster dersom en måned i beregningen mangler bosituasjon`() {
        val beregning = beregning(periode = år(2021), satsFactory = satsFactory)

        shouldThrow<IllegalArgumentException> {
            beregning.lagSatsoversikt(
                listOf(bosituasjongrunnlagEnslig(periode = Periode.create(1.juni(2021), 31.desember(2021)))),
            )
        }.message shouldContain "Mangler bosituasjon for måned"
    }

    private fun beregningMedBosituasjoner(vararg bosituasjoner: Bosituasjon.Fullstendig): Beregning {
        val periode = Periode.create(
            bosituasjoner.minOf { it.periode.fraOgMed },
            bosituasjoner.maxOf { it.periode.tilOgMed },
        )
        val beregningsgrunnlag = Beregningsgrunnlag.create(
            beregningsperiode = periode,
            uføregrunnlag = nonEmptyListOf(uføregrunnlagForventetInntekt0(periode = periode)),
            fradragFraSaksbehandler = emptyList(),
        )
        return BeregningFactory(clock = fixedClock).ny(
            fradrag = beregningsgrunnlag.fradrag,
            beregningsperioder = bosituasjoner.map {
                Beregningsperiode(
                    it.periode,
                    it.utledBeregningsstrategi(satsFactory = satsFactory, sakstype = Sakstype.UFØRE),
                )
            },
        )
    }
}
