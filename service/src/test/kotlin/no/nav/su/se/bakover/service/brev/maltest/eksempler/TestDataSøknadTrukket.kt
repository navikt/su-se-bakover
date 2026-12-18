package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingTrukketPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

val søknadTrukketPdf = SøknadsbehandlingTrukketPdfInnhold(
    sakstype = Sakstype.UFØRE,
    saksbehandlerNavn = "",
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
    søknadMottatt = LocalDate.of(2020, 8, 1),
    trukketDato = LocalDate.of(2020, 8, 3),
)
