package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.bygger.maler.dokument.SøknadPdfInnhold
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.Boforhold
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.EktefellePartnerSamboer
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.HarSøktAlderspensjon
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.SøknadsinnholdAlder
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.SøknadsinnholdUføre
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.Uførevedtak
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.Utenlandsopphold
import no.nav.su.se.bakover.test.søknad.boforhold
import no.nav.su.se.bakover.test.søknad.ektefelle
import no.nav.su.se.bakover.test.søknad.forNavDigitalSøknad
import no.nav.su.se.bakover.test.søknad.forNavPapirsøknad
import no.nav.su.se.bakover.test.søknad.søknadinnholdUføre
import no.nav.su.se.bakover.test.søknad.søknadsinnholdAlder

private val epsFnr = Fnr("01010101010")

/**
 * Typet generator for søknad. `SøknadInnhold` er en domenetype med egne regler, så den generelle generatoren
 * beholder den uendret. Her varieres grenene søknadsmalen velger mellom: hvem søker deler bolig med, om
 * ektefellens formue og inntekt skal vises, utenlandsopphold, papir- eller digital søknad og ja/nei-svarene
 * som skiller alder og uføre. Resten hentes fra eksempelet.
 */
internal fun søknadsvarianter(eksempel: SøknadPdfInnhold): Arb<SøknadPdfInnhold> = arbitrary { kilde ->
    val random = kilde.random
    val innhold = eksempel.søknadInnhold
    val delerBoligMed = (listOf(null) + Boforhold.DelerBoligMed.entries).random(random)
    val boforhold = boforhold(
        borOgOppholderSegINorge = innhold.boforhold.borOgOppholderSegINorge,
        delerBolig = delerBoligMed != null,
        delerBoligMed = delerBoligMed,
        ektefellePartnerSamboer = if (delerBoligMed == Boforhold.DelerBoligMed.EKTEMAKE_SAMBOER) {
            innhold.boforhold.ektefellePartnerSamboer ?: EktefellePartnerSamboer(erUførFlyktning = false, fnr = epsFnr)
        } else {
            null
        },
        innlagtPåInstitusjon = innhold.boforhold.innlagtPåInstitusjon?.takeIf { random.nextBoolean() },
        oppgittAdresse = innhold.boforhold.oppgittAdresse,
    )
    val ektefelle = innhold.ektefelle ?: ektefelle()
    val utenlandsopphold = listOf(
        innhold.utenlandsopphold,
        Utenlandsopphold(registrertePerioder = null, planlagtePerioder = null),
        Utenlandsopphold(registrertePerioder = innhold.utenlandsopphold.registrertePerioder, planlagtePerioder = null),
    ).random(random)
    val forNav = listOf(innhold.forNav, forNavDigitalSøknad(), forNavPapirsøknad()).random(random)

    val søknadInnhold = when (innhold) {
        is SøknadsinnholdAlder -> søknadsinnholdAlder(
            harSøktAlderspensjon = HarSøktAlderspensjon(random.nextBoolean()),
            oppholdstillatelseAlder = innhold.oppholdstillatelseAlder,
            oppholdstillatelse = innhold.oppholdstillatelse,
            personopplysninger = innhold.personopplysninger,
            boforhold = boforhold,
            utenlandsopphold = utenlandsopphold,
            inntektOgPensjon = innhold.inntektOgPensjon,
            formue = innhold.formue,
            forNav = forNav,
            // Ektefelle kan bare mangle når søker ikke bor med ektefelle eller samboer.
            ektefelle = ektefelle.takeIf { delerBoligMed == Boforhold.DelerBoligMed.EKTEMAKE_SAMBOER || random.nextBoolean() },
        )

        is SøknadsinnholdUføre -> søknadinnholdUføre(
            uførevedtak = Uførevedtak(random.nextBoolean()),
            personopplysninger = innhold.personopplysninger,
            flyktningsstatus = innhold.flyktningsstatus,
            boforhold = boforhold,
            utenlandsopphold = utenlandsopphold,
            oppholdstillatelse = innhold.oppholdstillatelse,
            inntektOgPensjon = innhold.inntektOgPensjon,
            formue = innhold.formue,
            forNav = forNav,
            ektefelle = ektefelle,
        )
    }
    eksempel.copy(søknadInnhold = søknadInnhold)
}
