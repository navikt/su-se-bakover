package vilkår.skatt.application

import dokument.domain.PdfByggerKlientFeil
import person.domain.KunneIkkeHentePerson

sealed interface KunneIkkeHenteOgLagePdfAvSkattegrunnlag {

    data class KunneIkkeHenteSkattemelding(val originalFeil: vilkår.skatt.domain.KunneIkkeHenteSkattemelding) : KunneIkkeHenteOgLagePdfAvSkattegrunnlag

    data class FeilVedHentingAvPerson(val originalFeil: KunneIkkeHentePerson) : KunneIkkeHenteOgLagePdfAvSkattegrunnlag
    data class FeilVedPdfGenerering(val originalFeil: PdfByggerKlientFeil) : KunneIkkeHenteOgLagePdfAvSkattegrunnlag
}
