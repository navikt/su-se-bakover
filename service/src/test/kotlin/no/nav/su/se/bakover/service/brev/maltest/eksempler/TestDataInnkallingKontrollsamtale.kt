package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KontrollsamtaleInnkallingPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype

val innkallingKontrollsamtalePdf = KontrollsamtaleInnkallingPdfInnhold(
    sakstype = Sakstype.UFØRE,
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
)
