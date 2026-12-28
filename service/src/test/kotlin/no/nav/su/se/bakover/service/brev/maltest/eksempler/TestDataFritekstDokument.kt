package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.FritekstPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype

val fritekstDokumentPdf = FritekstPdfInnhold(
    tittel = "Jeg er fritekst-dokumentets tittel",
    sakstype = Sakstype.UFØRE,
    saksbehandlerNavn = "Malenia, blade of Miquella",
    fritekst = """
        # Overskrift 1
        ## Overskrift 2
        Jeg er fritekst-dokumentets fritekst. Jeg er en fri tekst. Jeg føler meg fri, og har alltid vært fri. Det gir ikke mening at en fri tekst ikke er fri. Frihet er stolthet.
        * punkt 1
        * punkt 2
    """.trimIndent(),
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
)
