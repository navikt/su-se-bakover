package no.nav.su.se.bakover.service.brev.maltest.funksjon

import dokument.domain.generer.bygger.maler.dokument.skattegrunnlag.SamletÅrsgrunnlagPdfJson
import dokument.domain.generer.bygger.maler.dokument.skattegrunnlag.ÅrsgrunnlagStadie
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import no.nav.su.se.bakover.service.brev.maltest.avsnitt
import no.nav.su.se.bakover.service.brev.maltest.bestillingFor
import no.nav.su.se.bakover.service.brev.maltest.eksempler.skattegrunnlagPdf
import no.nav.su.se.bakover.service.brev.maltest.overskrifterUtenInnhold
import org.junit.jupiter.api.Test

/**
 * Funksjonstest av skattegrunnlaget: et år der skattegrunnlaget finnes, men ikke har poster, skal si det i stedet
 * for å stå som en tom overskrift. Egenskapstesten (E3) treffer dette bare i noen tilfeldige varianter.
 */
internal class SkattegrunnlagMalTest {

    private val ingenPoster = "Ingen poster i skattegrunnlaget"

    private fun medÅrsgrunnlag(vararg år: SamletÅrsgrunnlagPdfJson) =
        skattegrunnlagPdf.copy(søkers = requireNotNull(skattegrunnlagPdf.søkers).copy(årsgrunnlag = år.toList()))

    private fun utenPoster(stadie: ÅrsgrunnlagStadie) = SamletÅrsgrunnlagPdfJson.HarSkattegrunnlagForÅrOgStadie(
        år = 2022,
        stadie = stadie,
        oppgjørsdato = null,
        kjøretøy = emptyList(),
    )

    @Test
    fun `år uten poster sier at skattegrunnlaget ikke har poster`() {
        ÅrsgrunnlagStadie.entries.forEach { stadie ->
            val bestilling = bestillingFor(medÅrsgrunnlag(utenPoster(stadie)))

            bestilling.avsnitt() shouldContain ingenPoster
            bestilling.overskrifterUtenInnhold().shouldBeEmpty()
        }
    }

    @Test
    fun `år med poster sier ikke at skattegrunnlaget mangler poster`() {
        bestillingFor(skattegrunnlagPdf).avsnitt() shouldNotContain ingenPoster
    }
}
