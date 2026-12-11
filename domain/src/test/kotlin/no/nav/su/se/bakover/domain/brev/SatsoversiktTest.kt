package no.nav.su.se.bakover.domain.brev

import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.april
import no.nav.su.se.bakover.common.domain.tid.desember
import no.nav.su.se.bakover.common.domain.tid.juni
import no.nav.su.se.bakover.common.domain.tid.mai
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.common.tid.periode.år
import no.nav.su.se.bakover.test.bosituasjongrunnlagEnslig
import no.nav.su.se.bakover.test.bosituasjongrunnlagEpsUførFlyktning
import no.nav.su.se.bakover.test.satsFactoryTestPåDato
import org.junit.jupiter.api.Test
import java.time.LocalDate

internal class SatsoversiktTest {
    @Test
    fun `tar høyde for endringer i sats`() {
        Satsoversikt.fra(
            listOf(
                bosituasjongrunnlagEnslig(periode = år(2021)),
            ),
            satsFactory = satsFactoryTestPåDato(påDato = 21.mai(2021)),
            sakstype = Sakstype.UFØRE,
        ) shouldBe Satsoversikt(
            perioder = listOf(
                Satsoversikt.Satsperiode(
                    fraOgMed = LocalDate.of(2021, 1, 1),
                    tilOgMed = LocalDate.of(2021, 4, 30),
                    sats = "høy",
                    satsBeløp = 20946,
                    satsGrunn = "ENSLIG",
                ),
                Satsoversikt.Satsperiode(
                    fraOgMed = LocalDate.of(2021, 5, 1),
                    tilOgMed = LocalDate.of(2021, 12, 31),
                    sats = "høy",
                    satsBeløp = 21989,
                    satsGrunn = "ENSLIG",
                ),
            ),
        )
    }

    @Test
    fun `håndterer forskjellige bosituasjoner`() {
        Satsoversikt.fra(
            listOf(
                bosituasjongrunnlagEnslig(periode = Periode.create(1.april(2021), 31.mai(2021))),
                bosituasjongrunnlagEpsUførFlyktning(periode = Periode.create(1.juni(2021), 31.desember(2021))),
            ),
            satsFactory = satsFactoryTestPåDato(påDato = 21.mai(2021)),
            sakstype = Sakstype.UFØRE,
        ) shouldBe Satsoversikt(
            perioder = listOf(
                Satsoversikt.Satsperiode(
                    fraOgMed = LocalDate.of(2021, 4, 1),
                    tilOgMed = LocalDate.of(2021, 4, 30),
                    sats = "høy",
                    satsBeløp = 20946,
                    satsGrunn = "ENSLIG",
                ),
                Satsoversikt.Satsperiode(
                    fraOgMed = LocalDate.of(2021, 5, 1),
                    tilOgMed = LocalDate.of(2021, 5, 31),
                    sats = "høy",
                    satsBeløp = 21989,
                    satsGrunn = "ENSLIG",
                ),
                Satsoversikt.Satsperiode(
                    fraOgMed = LocalDate.of(2021, 6, 1),
                    tilOgMed = LocalDate.of(2021, 12, 31),
                    sats = "ordinær",
                    satsBeløp = 20216,
                    satsGrunn = "DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING",
                ),
            ),
        )
    }
}
