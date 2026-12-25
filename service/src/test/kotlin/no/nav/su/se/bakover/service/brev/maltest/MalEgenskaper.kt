package no.nav.su.se.bakover.service.brev.maltest

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.PdfBestilling
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import no.nav.brev.brevbaker.markup.outline.Block
import no.nav.su.se.bakover.common.jsonNode
import no.nav.su.se.bakover.common.serialize

/** En egenskap som skal gjelde for alle maler, uansett hvilket innhold de får. */
internal class MalEgenskap(
    val navn: String,
    val sjekk: (eksempel: MalEksempel<*>, innhold: PdfInnhold) -> Unit,
)

/**
 * Tegn på at en verdi er skrevet ut med toString(): `null`, data-klasser (`Navn(fornavn=`) og ISO-datoer
 * (`2021-01-01`) fra en LocalDate, LocalDateTime eller Tidspunkt som mangler formatering.
 */
private val lekkasje = Regex("""\bnull\b|\w+\(\w+=|\b\d{4}-\d{2}-\d{2}\b""")

internal val malEgenskaper: List<MalEgenskap> = listOf(
    MalEgenskap("E1 lager bestilling uten å feile") { _, innhold ->
        bestillingFor(innhold)
    },

    MalEgenskap("E2 samme innhold gir lik bestilling") { _, innhold ->
        utenIder(bestillingFor(innhold)) shouldBe utenIder(bestillingFor(innhold))
    },

    MalEgenskap("E3 ingen tomme blokker, ugyldige linjeskift eller overskrifter uten innhold") { _, innhold ->
        val bestilling = bestillingFor(innhold)
        bestilling.blokkproblemer().shouldBeEmpty()
        withClue("overskrifter uten innhold") { bestilling.overskrifterUtenInnhold().shouldBeEmpty() }
    },

    MalEgenskap("E4 tabellradene har like mange celler som kolonner") { _, innhold ->
        bestillingFor(innhold).toppblokker().filterIsInstance<Block.Table>().forEach { tabell ->
            tabell.rows.map { it.cells.size }.filter { it != tabell.header.colSpec.size }.shouldBeEmpty()
        }
    },

    MalEgenskap("E5 ingen null, toString() eller ISO-dato i teksten") { _, innhold ->
        bestillingFor(innhold).alleTekster().filter { lekkasje.containsMatchIn(it) }.shouldBeEmpty()
    },

    // Forventningen kommer fra eksempelet, så et felt som forsvinner gjør testen rød.
    MalEgenskap("E6 saksinformasjonen er utfylt og samsvarer med personalia") { eksempel, innhold ->
        val bestilling = bestillingFor(innhold)
        val saksinfo = bestilling.saksinfo()
        val personalia = eksempel.forventetSaksinfo(innhold)
        if (personalia == null) {
            withClue("malen skal ikke vise saksinformasjon") {
                saksinfo.navn.shouldBeNull()
                saksinfo.fødselsnummer.shouldBeNull()
                saksinfo.saksnummer.shouldBeNull()
            }
        } else {
            val navn = saksinfo.navn.shouldNotBeNull()
            navn shouldContain personalia.fornavn
            navn shouldContain personalia.etternavn
            saksinfo.saksnummer shouldBe personalia.saksnummer.toString()
            if (bestilling is PdfBestilling.Brev) saksinfo.fødselsnummer shouldBe personalia.fødselsnummer
        }
    },

    // Sporer data, ikke ordlyd: det saksbehandleren skrev, skal stå i brevet i samme rekkefølge og like mange ganger.
    MalEgenskap("E7 innsendt tekst kommer fram i rekkefølge") sjekk@{ eksempel, innhold ->
        val innsendt = eksempel.innsendtTekstI(innhold) ?: return@sjekk
        val linjer = innsendt.lines().map { normaliser(eksempel.innsendtTekstformat.synligLinje(it)) }.filter { it.isNotEmpty() }
        val tekst = bestillingFor(innhold).tekst()
        var fra = 0
        linjer.forEach { linje ->
            val treff = tekst.indexOf(linje, fra)
            withClue("«$linje» mangler etter posisjon $fra") { (treff >= 0) shouldBe true }
            fra = treff + linje.length
        }
        // Telles mot innsendt tekst som helhet, slik at en linje som er del av en annen linje telles likt på begge sider.
        val innsendtSamlet = normaliser(linjer.joinToString(" "))
        linjer.distinct().forEach { linje ->
            withClue("«$linje» skal stå like mange ganger som i innsendt tekst") {
                tekst.antallForekomster(linje) shouldBe innsendtSamlet.antallForekomster(linje)
            }
        }
    },

    MalEgenskap("E8 bestillingen kan serialiseres slik klienten gjør") { _, innhold ->
        serialize(bestillingFor(innhold).forespørsel()).shouldNotBeBlank()
    },
)

private fun String.antallForekomster(del: String): Int = split(del).size - 1

/** Elementene i markup-treet har id-er. Sammenligningen skal ikke avhenge av dem. */
private fun utenIder(bestilling: PdfBestilling): JsonNode =
    jsonNode(serialize(bestilling.forespørsel())).also { fjernIder(it) }

private fun fjernIder(node: JsonNode) {
    if (node is ObjectNode) node.remove("id")
    node.forEach { fjernIder(it) }
}
