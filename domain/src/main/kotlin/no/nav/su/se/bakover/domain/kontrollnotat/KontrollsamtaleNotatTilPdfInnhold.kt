package no.nav.su.se.bakover.domain.kontrollnotat

import dokument.domain.generer.bygger.maler.KontrollnotatPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.tid.periode.Periode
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
        utenlandsoppholdDatoer = utenlandsoppholdDatoer.map { it.toPeriode() },
        harPlanerOmUtenlandsreise = harPlanerOmUtenlandsreise,
        planlagteUtenlandsreiseDatoer = planlagteUtenlandsreiseDatoer.map { it.toPeriode() },
        reiseDokumentasjon = reiseDokumentasjon,
        økonomiskSituasjon = økonomiskSituasjon,
        andreForhold = andreForhold,
        skatteOpplysninger = skatteOpplysninger,
        fritekst = fritekst,
    )

fun KontrollsamtaleReiseDato.toPeriode() = Periode.create(utreiseDato, innreiseDato)
