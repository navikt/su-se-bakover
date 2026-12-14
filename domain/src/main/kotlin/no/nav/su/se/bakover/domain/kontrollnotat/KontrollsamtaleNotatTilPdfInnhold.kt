package no.nav.su.se.bakover.domain.kontrollnotat

import dokument.domain.generer.bygger.maler.dokument.KontrollnotatPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import person.domain.Person
import java.time.Clock
import java.time.LocalDateTime

fun KontrollsamtaleNotat.toPdfInnhold(sakstype: Sakstype, saksnummer: Saksnummer, navn: Person.Navn, clock: Clock) =
    KontrollnotatPdfInnhold(
        sakstype = sakstype,
        saksnummer = saksnummer,
        navn = navn,
        dagensDatoOgTidspunkt = LocalDateTime.now(clock.withZone(zoneIdOslo)),
        personligOppmøte = personligOppmøte,
        fullmaktOgLegeerklæring = fullmaktOgLegeerklæring,
        originalPass = originalPass,
        gyldigPass = gyldigPass,
        harVærtUtenlands = harVærtUtenlands,
        utenlandsoppholdDatoer = utenlandsoppholdDatoer.map { it.toDatoIntervall() },
        harPlanerOmUtenlandsreise = harPlanerOmUtenlandsreise,
        planlagteUtenlandsreiseDatoer = planlagteUtenlandsreiseDatoer.map { it.toDatoIntervall() },
        reiseDokumentasjon = reiseDokumentasjon,
        økonomiskSituasjon = økonomiskSituasjon,
        andreForhold = andreForhold,
        skatteOpplysninger = skatteOpplysninger,
        fritekst = fritekst,
    )

/** Reisedatoer følger ikke månedsgrenser, derfor [DatoIntervall] og ikke [no.nav.su.se.bakover.common.tid.periode.Periode]. */
fun KontrollsamtaleReiseDato.toDatoIntervall() = DatoIntervall(utreiseDato, innreiseDato)
