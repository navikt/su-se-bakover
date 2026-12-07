package no.nav.su.se.bakover.web.routes.skatt.kontrakt

import arrow.core.nonEmptyListOf
import arrow.core.right
import no.nav.su.se.bakover.common.serialize
import no.nav.su.se.bakover.test.skatt.nySamletSkattegrunnlagForÅrOgStadieOppgjør
import no.nav.su.se.bakover.test.skatt.nySamletSkattegrunnlagForÅrOgStadieOppgjørMedFeilIÅrsgrunnlag
import no.nav.su.se.bakover.test.skatt.nySkattegrunnlag
import no.nav.su.se.bakover.web.Frontendkontrakt
import no.nav.su.se.bakover.web.routes.skatt.SkattegrunnlagJSON.Companion.toJSON
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import vilkår.skatt.domain.Skattegrunnlag
import java.time.Year

@Frontendkontrakt
internal class SkattegrunnlagJsonTest {

    @Test
    fun `serialiserer begge variantene av årsgrunnlag med typefelt`() {
        val skattegrunnlag = nySkattegrunnlag(
            årsgrunnlag = nonEmptyListOf(
                nySamletSkattegrunnlagForÅrOgStadieOppgjør(
                    oppslag = Skattegrunnlag.SkattegrunnlagForÅr(oppgjørsdato = null).right(),
                ),
                nySamletSkattegrunnlagForÅrOgStadieOppgjørMedFeilIÅrsgrunnlag(
                    inntektsÅr = Year.of(2022),
                ),
            ),
        )

        JSONAssert.assertEquals(
            """
                {
                  "fnr": "${skattegrunnlag.fnr}",
                  "hentetTidspunkt": "2021-01-01T01:02:03.456789Z",
                  "årsgrunnlag": [
                    {
                      "type": "Grunnlag",
                      "grunnlag": {
                        "oppgjørsdato": null,
                        "formue": [],
                        "inntekt": [],
                        "inntektsfradrag": [],
                        "formuesfradrag": [],
                        "verdsettingsrabattSomGirGjeldsreduksjon": [],
                        "oppjusteringAvEierinntekter": [],
                        "annet": []
                      },
                      "stadie": "OPPGJØR",
                      "inntektsår": 2021
                    },
                    {
                      "type": "Feil",
                      "error": {
                        "message": "Ingen summert skattegrunnlag funnet på oppgitt fødselsnummer og inntektsår",
                        "code": "ingen_skattegrunnlag_for_gitt_fnr_og_år"
                      },
                      "inntektsår": 2022
                    }
                  ],
                  "saksbehandler": "${skattegrunnlag.saksbehandler}",
                  "årSpurtFor": {"fra": 2021, "til": 2022}
                }
            """.trimIndent(),
            serialize(skattegrunnlag.toJSON()),
            JSONCompareMode.STRICT,
        )
    }
}
