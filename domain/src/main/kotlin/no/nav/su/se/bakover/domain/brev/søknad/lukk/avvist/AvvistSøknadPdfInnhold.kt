package no.nav.su.se.bakover.domain.brev.søknad.lukk.avvist

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingAvvistPdfInnhold
import no.nav.su.se.bakover.domain.brev.command.SøknadsbehandlingAvvistBrevCommand

fun SøknadsbehandlingAvvistBrevCommand.tilAvvistSøknadPdfInnhold(
    personalia: PersonaliaPdfInnhold,
    saksbehandlerNavn: String,
): PdfInnhold {
    return SøknadsbehandlingAvvistPdfInnhold(
        sakstype = sakstype,
        personalia = personalia,
        saksbehandlerNavn = saksbehandlerNavn,
        fritekst = fritekst,
    )
}
