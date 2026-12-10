package no.nav.su.se.bakover.service.brev.maltest.funksjon

import dokument.domain.generer.bygger.dagOgMåned
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldNotEndWith
import no.nav.su.se.bakover.service.brev.maltest.ATTESTANT
import no.nav.su.se.bakover.service.brev.maltest.SAKSBEHANDLER
import no.nav.su.se.bakover.service.brev.maltest.avsnittMed
import no.nav.su.se.bakover.service.brev.maltest.bestillingFor
import no.nav.su.se.bakover.service.brev.maltest.klageAvvist
import no.nav.su.se.bakover.service.brev.maltest.klageOversendt
import no.nav.su.se.bakover.service.brev.maltest.saksinfo
import no.nav.su.se.bakover.service.brev.maltest.signerende
import no.nav.su.se.bakover.service.brev.maltest.tekst
import no.nav.su.se.bakover.service.brev.maltest.tittel
import org.junit.jupiter.api.Test

/** Funksjonstest av klagebrevene: at bruker og dødsbo får tittel, adressat og rettigheter rettet til seg. */
internal class KlageMalTest {

    private val dødsboTillegg = "v/dødsbo"

    @Test
    fun `oversendelse til bruker gir brukers rett til innsyn`() {
        val tekst = bestillingFor(klageOversendt(dødsbo = false)).tekst()

        tekst shouldContain "Du har rett til innsyn"
        tekst shouldNotContain "Boet har rett til innsyn"
    }

    @Test
    fun `oversendelse til dødsbo gir boets rett til innsyn`() {
        val tekst = bestillingFor(klageOversendt(dødsbo = true)).tekst()

        tekst shouldContain "Boet har rett til innsyn"
        tekst shouldNotContain "Du har rett til innsyn"
    }

    @Test
    fun `oversendelse viser når klagen ble mottatt`() {
        val innhold = klageOversendt(dødsbo = false)

        bestillingFor(innhold).avsnittMed("som vi mottok") shouldContain innhold.klageDato.dagOgMåned()
    }

    @Test
    fun `klagebrevene er signert av saksbehandler og attestant`() {
        listOf(klageOversendt(dødsbo = false), klageAvvist(dødsbo = false)).forEach {
            bestillingFor(it).signerende() shouldContainExactly listOf(SAKSBEHANDLER, ATTESTANT)
        }
    }

    @Test
    fun `avvist klage fra bruker har brukers tittel og adressat`() {
        val bestilling = bestillingFor(klageAvvist(dødsbo = false))

        bestilling.tittel() shouldBe "Nav har avvist klagen din"
        (bestilling.saksinfo().navn ?: "") shouldNotEndWith dødsboTillegg
        bestilling.tekst() shouldContain "Du har rett til å klage"
    }

    @Test
    fun `avvist klage fra dødsbo har boets tittel og adressat`() {
        val bestilling = bestillingFor(klageAvvist(dødsbo = true))

        bestilling.tittel() shouldBe "Nav har avvist dødsboets klage"
        (bestilling.saksinfo().navn ?: "") shouldEndWith dødsboTillegg
        bestilling.tekst() shouldContain "Boet har rett til å klage"
        bestilling.tekst() shouldNotContain "Du har rett til å klage"
    }
}
