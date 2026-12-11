package dokument.domain.generer.bygger

import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import no.nav.su.se.bakover.common.tid.periode.Periode
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Forventede verdier er hardkodet, slik at en endring i formatet synes i brevteksten og fanges her.
 */
internal class PdfByggerFormateringTest {

    @Test
    fun `dagOgMåned gir dag, norsk månedsnavn og år`() {
        LocalDate.of(2021, 1, 1).dagOgMåned() shouldBe "1. januar 2021"
        LocalDate.of(2021, 2, 2).dagOgMåned() shouldBe "2. februar 2021"
        LocalDate.of(2021, 3, 3).dagOgMåned() shouldBe "3. mars 2021"
        LocalDate.of(2021, 4, 4).dagOgMåned() shouldBe "4. april 2021"
        LocalDate.of(2021, 5, 5).dagOgMåned() shouldBe "5. mai 2021"
        LocalDate.of(2021, 6, 6).dagOgMåned() shouldBe "6. juni 2021"
        LocalDate.of(2021, 7, 7).dagOgMåned() shouldBe "7. juli 2021"
        LocalDate.of(2021, 8, 8).dagOgMåned() shouldBe "8. august 2021"
        LocalDate.of(2021, 9, 9).dagOgMåned() shouldBe "9. september 2021"
        LocalDate.of(2021, 10, 10).dagOgMåned() shouldBe "10. oktober 2021"
        LocalDate.of(2021, 11, 11).dagOgMåned() shouldBe "11. november 2021"
        LocalDate.of(2021, 12, 12).dagOgMåned() shouldBe "12. desember 2021"
    }

    @Test
    fun `dagOgMåned håndterer skuddår`() {
        LocalDate.of(2020, 2, 29).dagOgMåned() shouldBe "29. februar 2020"
        LocalDate.of(2024, 2, 29).dagOgMåned() shouldBe "29. februar 2024"
    }

    @Test
    fun `dato gir numerisk format med ledende null`() {
        LocalDate.of(2020, 5, 1).dato() shouldBe "01.05.2020"
        LocalDate.of(2020, 12, 31).dato() shouldBe "31.12.2020"
    }

    @Test
    fun `fraOgMedTilOgMed gir periode i løpende tekst`() {
        Periode.create(LocalDate.of(2020, 5, 1), LocalDate.of(2020, 5, 31)).fraOgMedTilOgMed() shouldBe
            "fra 1. mai 2020 til og med 31. mai 2020"
    }

    @Test
    fun `fraOgTilDato gir numerisk periode for tabellceller`() {
        Periode.create(LocalDate.of(2020, 5, 1), LocalDate.of(2020, 5, 31)).fraOgTilDato() shouldBe
            "01.05.2020 - 31.05.2020"
    }

    @Test
    fun `periodeformatering virker for datointervall som ikke dekker hele måneder`() {
        DatoIntervall(LocalDate.of(2023, 1, 15), LocalDate.of(2023, 2, 10)).fraOgTilDato() shouldBe
            "15.01.2023 - 10.02.2023"
    }

    @Test
    fun `datoOgTidspunkt gir dato og klokkeslett uten sekunder`() {
        LocalDateTime.of(2021, 1, 1, 12, 0).datoOgTidspunkt() shouldBe "01.01.2021 12:00"
        LocalDateTime.of(2021, 1, 1, 9, 5, 59).datoOgTidspunkt() shouldBe "01.01.2021 09:05"
    }
}
