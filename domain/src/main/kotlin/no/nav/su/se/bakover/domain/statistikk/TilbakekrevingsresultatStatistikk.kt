package no.nav.su.se.bakover.domain.statistikk

import tilbakekreving.domain.vurdering.VurderingerMedKrav

enum class TilbakekrevingsresultatStatistikk {
    // TODO bjg hva skal riktig verdi være her?
    SKAL_TILBAKEKREVE,
    SKAL_IKKE_TILBAKEKREVE,
}

fun utledResultat(
    vurderingerMedKrav: VurderingerMedKrav,
): TilbakekrevingsresultatStatistikk =
    if (vurderingerMedKrav.minstEnPeriodeSkalTilbakekreves()) {
        TilbakekrevingsresultatStatistikk.SKAL_TILBAKEKREVE
    } else {
        TilbakekrevingsresultatStatistikk.SKAL_IKKE_TILBAKEKREVE
    }
