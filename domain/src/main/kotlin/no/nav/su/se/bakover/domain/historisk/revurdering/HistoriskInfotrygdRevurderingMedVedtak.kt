package no.nav.su.se.bakover.domain.historisk.revurdering

import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.periode.Måned
import java.math.BigDecimal

data class HistoriskInfotrygdRevurderingMedVedtak(
    val revurdering: HistoriskInfotrygdRevurdering,
    val vedtak: IverksatteMånedsresultater?,
) {
    fun oppsummerVedtak(): Vedtaksoppsummering? = vedtak?.let { iverksattVedtak ->
        val månedsbeløp = iverksattVedtak.månedsresultater.mapValues { (_, resultat) ->
            when (resultat) {
                is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> resultat.beløp
                is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> BigDecimal.ZERO
            }
        }
        Vedtaksoppsummering(
            id = iverksattVedtak.vedtakId,
            iverksatt = iverksattVedtak.iverksatt,
            resultat = vedtaksresultat(iverksattVedtak, månedsbeløp),
            månedsbeløp = månedsbeløp,
        )
    }

    private fun vedtaksresultat(
        vedtak: IverksatteMånedsresultater,
        månedsbeløp: Map<Måned, BigDecimal>,
    ): Resultat {
        if (vedtak.månedsresultater.values.all { it is HistoriskInfotrygdRevurdertMånedsresultat.Opphør }) {
            return Resultat.OPPHØR
        }
        val tidligereBeløp = checkNotNull(revurdering.simulering) {
            "Iverksatt historisk vedtak med ytelse mangler lagret simulering"
        }.tidligereVedtaksbeløp
        val endringer = månedsbeløp.map { (måned, beløp) -> beløp.compareTo(tidligereBeløp.getValue(måned)) }
        return when {
            endringer.any { it > 0 } -> Resultat.ETTERBETALING
            endringer.any { it < 0 } -> Resultat.FEILUTBETALING
            else -> Resultat.INGEN_ENDRING
        }
    }

    data class Vedtaksoppsummering(
        val id: HistoriskInfotrygdRevurderingsvedtakId,
        val iverksatt: Tidspunkt,
        val resultat: Resultat,
        val månedsbeløp: Map<Måned, BigDecimal>,
    )

    enum class Resultat {
        OPPHØR,
        ETTERBETALING,
        FEILUTBETALING,
        INGEN_ENDRING,
    }
}
