package no.nav.su.se.bakover.web.routes.dokument

import dokument.domain.KunneIkkeLageDokument
import io.ktor.http.HttpStatusCode
import no.nav.su.se.bakover.common.infrastructure.web.Feilresponser
import no.nav.su.se.bakover.common.infrastructure.web.Resultat

fun KunneIkkeLageDokument.tilResultat(): Resultat {
    return when (this) {
        is KunneIkkeLageDokument.FantIkkePerson -> Feilresponser.fantIkkePerson.copy(
            httpCode = HttpStatusCode.InternalServerError,
        )
        is KunneIkkeLageDokument.KunneIkkeHenteNavnForSaksbehandlere -> Feilresponser.fantIkkeSaksbehandlerEllerAttestant.copy(
            httpCode = HttpStatusCode.InternalServerError,
        )

        is KunneIkkeLageDokument.FeilVedGenereringAvPdf -> Feilresponser.feilVedGenereringAvDokument
        is KunneIkkeLageDokument.FeilVedGenereringAvForside -> Feilresponser.feilVedGenereringAvDokument
        is KunneIkkeLageDokument.FeilVedSammenslåingAvPdfOgVedlegg -> Feilresponser.feilVedGenereringAvDokument
    }
}
