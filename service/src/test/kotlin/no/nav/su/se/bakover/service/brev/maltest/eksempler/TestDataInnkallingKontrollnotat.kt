package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.bygger.maler.KontrollnotatPdfInnhold
import dokument.domain.generer.bygger.toDokumentTidspunkt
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
    dagensDatoOgTidspunkt = LocalDateTime.of(2021, 1, 1, 12, 0).toDokumentTidspunkt(),
    personligOppmøte = true,
    fullmaktOgLegeerklæring = false,
    originalPass = true,
    gyldigPass = false,
    harVærtUtenlands = true,
    utenlandsoppholdDatoer = listOf("01.01.2020 - 31.01.2020", "01.03.2020 - 05.03.2020"),
    harPlanerOmUtenlandsreise = true,
    planlagteUtenlandsreiseDatoer = listOf("01.07.2021 - 31.07.2021"),
    reiseDokumentasjon = true,
    økonomiskSituasjon = false,
    andreForhold = true,
    skatteOpplysninger = true,
    fritekst = "Bruker møtte presis.\nHadde med alle dokumenter.\n\nIngen merknader.",

)
