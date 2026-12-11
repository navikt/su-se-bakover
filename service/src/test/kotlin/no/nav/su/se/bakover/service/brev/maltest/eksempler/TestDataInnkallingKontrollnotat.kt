package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.bygger.maler.KontrollnotatPdfInnhold
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import person.domain.Person
import java.time.LocalDateTime

val kontrollnotatPdf = KontrollnotatPdfInnhold(
    sakstype = Sakstype.UFØRE,
    saksnummer = Saksnummer(2021),
    navn = Person.Navn(
        fornavn = "Leeroy",
        mellomnavn = "Johnas",
        etternavn = "Jenkins",
    ),
    dagensDatoOgTidspunkt = LocalDateTime.of(2021, 1, 1, 12, 0),
    personligOppmøte = true,
    fullmaktOgLegeerklæring = false,
    originalPass = true,
    gyldigPass = false,
    harVærtUtenlands = true,
    // TODO disse legges til igjen etter fiks
    // DatoIntervall(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 31)),
    // DatoIntervall(LocalDate.of(2020, 3, 1), LocalDate.of(2020, 3, 5)),
    utenlandsoppholdDatoer = listOf(
        "2020.01.01 - 2020.01.31",
        "2020.03.01 - 2020.03.05",
    ),
    harPlanerOmUtenlandsreise = true,
    // TODO disse legges til igjen etter fiks
    // listOf(DatoIntervall(LocalDate.of(2021, 7, 1), LocalDate.of(2021, 7, 31))),
    planlagteUtenlandsreiseDatoer =
    listOf("2021.07.01 - 2021.07.31"),
    reiseDokumentasjon = true,
    økonomiskSituasjon = false,
    andreForhold = true,
    skatteOpplysninger = true,
    fritekst = "Bruker møtte presis.\nHadde med alle dokumenter.\n\nIngen merknader.",
)
