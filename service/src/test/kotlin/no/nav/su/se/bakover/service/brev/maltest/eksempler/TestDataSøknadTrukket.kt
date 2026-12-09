package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.TrukketSøknadPdfInnhold
import dokument.domain.generer.bygger.toBrevDato
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

val søknadTrukketPdf = TrukketSøknadPdfInnhold(
    sakstype = Sakstype.UFØRE,
    saksbehandlerNavn = "",
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
    søknadMottatt = LocalDate.of(2020, 8, 1).toBrevDato(),
    trukketDato = LocalDate.of(2020, 8, 3).toBrevDato(),
)
