package no.nav.su.se.bakover.domain.brev

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import vilkår.common.domain.Avslagsgrunn
import vilkår.common.domain.getDistinkteParagrafer

class AvslagsPdfInnholdTest {
    @Test
    fun `mapper avslagsgrunn til korrekt paragraf`() {
        mapOf(
            Avslagsgrunn.UFØRHET to listOf(1, 2),
            Avslagsgrunn.FLYKTNING to listOf(2, 3),
            Avslagsgrunn.OPPHOLDSTILLATELSE to listOf(3),
            Avslagsgrunn.PERSONLIG_OPPMØTE to listOf(17),
            Avslagsgrunn.FORMUE to listOf(8),
            Avslagsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE to listOf(1, 2, 3, 4),
            Avslagsgrunn.FOR_HØY_INNTEKT to listOf(5, 6, 7),
            Avslagsgrunn.SU_UNDER_MINSTEGRENSE to listOf(5, 6, 9),
            Avslagsgrunn.UTENLANDSOPPHOLD_OVER_90_DAGER to listOf(1, 2, 4),
            Avslagsgrunn.INNLAGT_PÅ_INSTITUSJON to listOf(12),
            Avslagsgrunn.MANGLENDE_DOKUMENTASJON to listOf(18),
        ).forEach { (avslagsgrunn, paragrafer) -> avslagsgrunn.paragrafer shouldBe paragrafer }
    }

    @Test
    fun `plukker ut distinkte paragrafer for tilfeller hvor flere grunner benytter samme paragraf`() {
        listOf(Avslagsgrunn.UFØRHET, Avslagsgrunn.FLYKTNING).getDistinkteParagrafer() shouldBe listOf(1, 2, 3)
        listOf(
            Avslagsgrunn.UFØRHET,
            Avslagsgrunn.BOR_OG_OPPHOLDER_SEG_I_NORGE,
        ).getDistinkteParagrafer() shouldBe listOf(1, 2, 3, 4)

        listOf(
            Avslagsgrunn.INNLAGT_PÅ_INSTITUSJON,
            Avslagsgrunn.FORMUE,
            Avslagsgrunn.UTENLANDSOPPHOLD_OVER_90_DAGER,
        ).getDistinkteParagrafer() shouldBe listOf(1, 2, 4, 8, 12)
    }
}
