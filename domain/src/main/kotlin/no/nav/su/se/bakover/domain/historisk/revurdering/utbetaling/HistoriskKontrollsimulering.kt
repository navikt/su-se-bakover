package no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling

import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.Periode
import java.math.BigDecimal
import java.time.LocalDate

fun HistoriskSimuleringsrespons.harSammeVirkningSom(
    kontroll: HistoriskSimuleringsrespons,
    periode: Periode,
    fnr: Fnr,
): Boolean {
    if (!erGyldigFor(fnr) || !kontroll.erGyldigFor(fnr)) return false
    val første = posteringerPerMåned(periode) ?: return false
    val ny = kontroll.posteringerPerMåned(periode) ?: return false
    return første == ny
}

private fun HistoriskSimuleringsrespons.posteringerPerMåned(
    periode: Periode,
): List<Map<Postering, Int>>? {
    val perioder = beregning?.perioder ?: return null
    val måneder = periode.måneder()
    val perMåned = perioder.groupBy { simulertPeriode ->
        måneder.singleOrNull { simulertPeriode.fraOgMed >= it.fraOgMed && simulertPeriode.tilOgMed <= it.tilOgMed }
            ?: return null
    }
    return måneder.map { måned ->
        val simulert = perMåned[måned] ?: return null
        val posteringer = simulert.flatMap { simulertMåned ->
            simulertMåned.utbetalinger.flatMap { utbetaling ->
                utbetaling.detaljer.map { detalj ->
                    Postering(
                        fagområde = utbetaling.fagområde.trim(),
                        fagsystemId = utbetaling.fagsystemId.trim(),
                        mottaker = utbetaling.utbetalesTilId.trim(),
                        feilkonto = utbetaling.feilkonto,
                        fraOgMed = detalj.faktiskFraOgMed,
                        tilOgMed = detalj.faktiskTilOgMed,
                        klassekode = detalj.klassekode.trim(),
                        klassetype = detalj.klasseType.trim(),
                        konto = detalj.konto.trim(),
                        korrigering = detalj.korrigering?.trim(),
                        beløp = detalj.beløp.stripTrailingZeros(),
                        sats = detalj.sats.stripTrailingZeros(),
                        tilbakeføring = detalj.tilbakeføring,
                    )
                }
            }
        }
        if (posteringer.isEmpty()) return null
        posteringer.groupingBy { it }.eachCount()
    }
}

private data class Postering(
    val fagområde: String,
    val fagsystemId: String,
    val mottaker: String,
    val feilkonto: Boolean,
    val fraOgMed: LocalDate,
    val tilOgMed: LocalDate,
    val klassekode: String,
    val klassetype: String,
    val konto: String,
    val korrigering: String?,
    val beløp: BigDecimal,
    val sats: BigDecimal,
    val tilbakeføring: Boolean,
)
