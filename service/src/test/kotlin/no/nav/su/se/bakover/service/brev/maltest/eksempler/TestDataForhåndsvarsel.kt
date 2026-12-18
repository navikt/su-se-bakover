package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingForhåndsvarselPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype

val forhåndsvarselPdf = RevurderingForhåndsvarselPdfInnhold(
    sakstype = Sakstype.UFØRE,
    saksbehandlerNavn = "",
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
    fritekst = "Her kommer det en lang fritekst om hvorfor vi vurderer saken din på nytt.",
)
