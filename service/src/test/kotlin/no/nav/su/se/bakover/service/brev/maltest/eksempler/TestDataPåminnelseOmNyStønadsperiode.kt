package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.PåminnelseNyStønadsperiodePdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import java.time.LocalDate

val påminnelseOmNyStønadsperiodePdf = PåminnelseNyStønadsperiodePdfInnhold(
    sakstype = Sakstype.UFØRE,
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 1234,
    ),
    utløpsdato = LocalDate.of(2022, 3, 31),
    uføreSomFyller67 = true,
)
