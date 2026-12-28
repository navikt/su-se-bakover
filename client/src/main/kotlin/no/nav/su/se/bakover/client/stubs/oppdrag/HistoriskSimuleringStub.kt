package no.nav.su.se.bakover.client.stubs.oppdrag

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.su.se.bakover.client.oppdrag.simulering.historisk.byggHistoriskMeldingMedFortsattYtelse
import no.nav.su.se.bakover.client.oppdrag.simulering.historisk.byggHistoriskOpphørsmelding
import no.nav.su.se.bakover.client.oppdrag.simulering.historisk.tilBetalingsmelding
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdOppdragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørsforespørsel
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringClient
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringsforespørsel
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringsrespons
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.KontrollsimulertHistoriskOpphør
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.KontrollsimulertHistoriskUtbetaling
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.KunneIkkeSimulereHistoriskUtbetaling
import no.nav.su.se.bakover.domain.oppdrag.avstemming.toFagområde
import økonomi.domain.simulering.Simulering
import økonomi.domain.simulering.SimulertMåned
import økonomi.domain.simulering.SimulertUtbetaling
import økonomi.domain.utbetaling.Utbetaling
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate

class HistoriskSimuleringStub(private val clock: Clock) : HistoriskSimuleringClient {
    override fun simulerHistorisk(
        forespørsel: HistoriskSimuleringsforespørsel,
    ): Either<KunneIkkeSimulereHistoriskUtbetaling, HistoriskSimuleringsrespons> =
        byggRespons(forespørsel.grunnlag, forespørsel.saksnummer, forespørsel.fnr, forespørsel.saksbehandler).right()

    override fun kontrollsimulerHistorisk(
        grunnlag: HistoriskInfotrygdOppdragsgrunnlag,
        utbetaling: Utbetaling.UtbetalingForSimulering,
    ): Either<KunneIkkeSimulereHistoriskUtbetaling, KontrollsimulertHistoriskUtbetaling> {
        val melding = byggHistoriskMeldingMedFortsattYtelse(grunnlag, utbetaling).getOrNull()?.tilBetalingsmelding()
            ?: return KunneIkkeSimulereHistoriskUtbetaling.UgyldigMeldingskandidat.left()
        val respons = byggRespons(grunnlag, utbetaling.saksnummer, utbetaling.fnr, utbetaling.behandler)
        return KontrollsimulertHistoriskUtbetaling(
            respons,
            utbetaling.toSimulertUtbetaling(respons.tilSimulering(grunnlag)).toOversendtUtbetaling(melding),
        ).right()
    }

    override fun kontrollsimulerRentOpphør(
        forespørsel: HistoriskOpphørsforespørsel,
    ): Either<KunneIkkeSimulereHistoriskUtbetaling, KontrollsimulertHistoriskOpphør> {
        val melding = byggHistoriskOpphørsmelding(forespørsel).getOrNull()?.tilBetalingsmelding()
            ?: return KunneIkkeSimulereHistoriskUtbetaling.UgyldigMeldingskandidat.left()
        val respons = byggRespons(forespørsel.grunnlag, forespørsel.saksnummer, forespørsel.fnr, forespørsel.attestant)
        return KontrollsimulertHistoriskOpphør(respons, melding, respons.tilSimulering(forespørsel.grunnlag)).right()
    }

    private fun HistoriskSimuleringsrespons.tilSimulering(grunnlag: HistoriskInfotrygdOppdragsgrunnlag): Simulering {
        val resultat = requireNotNull(beregning)
        return Simulering(
            gjelderId = resultat.gjelderId,
            gjelderNavn = resultat.gjelderNavn,
            datoBeregnet = resultat.datoBeregnet,
            nettoBeløp = resultat.beløp.intValueExact(),
            måneder = grunnlag.månedsresultater.map { (måned, månedsresultat) ->
                SimulertMåned(
                    måned,
                    (månedsresultat as? HistoriskInfotrygdRevurdertMånedsresultat.Ytelse)?.let {
                        SimulertUtbetaling(
                            fagSystemId = resultat.perioder.first().utbetalinger.single().fagsystemId,
                            utbetalesTilId = resultat.gjelderId,
                            utbetalesTilNavn = resultat.gjelderNavn,
                            forfall = resultat.datoBeregnet,
                            feilkonto = false,
                            detaljer = listOf(createOrdinær(måned.fraOgMed, måned.tilOgMed, it.beløp.intValueExact(), Sakstype.ALDER, 0)),
                        )
                    },
                )
            },
            rawResponse = råRespons,
        )
    }

    private fun byggRespons(
        grunnlag: HistoriskInfotrygdOppdragsgrunnlag,
        saksnummer: Saksnummer,
        fnr: Fnr,
        behandler: NavIdentBruker,
    ): HistoriskSimuleringsrespons {
        val datoBeregnet = LocalDate.now(clock)
        val stubmarkør = "LOKAL_STUB"
        val navn = "Lokal testperson"
        val fagområde = Sakstype.ALDER.toFagområde().toString()
        val fagsystemId = saksnummer.toString()
        val perioder = grunnlag.månedsresultater.map { (måned, resultat) ->
            val beløp = when (resultat) {
                is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse -> resultat.beløp
                is HistoriskInfotrygdRevurdertMånedsresultat.Opphør -> BigDecimal.ZERO
            }
            HistoriskSimuleringsrespons.Beregningsperiode(
                fraOgMed = måned.fraOgMed,
                tilOgMed = måned.tilOgMed,
                utbetalinger = listOf(
                    HistoriskSimuleringsrespons.Utbetaling(
                        fagområde = fagområde,
                        stoppnivåId = "lokal-$måned",
                        behandlendeEnhet = stubmarkør,
                        oppdragsId = "lokal-$fagsystemId",
                        fagsystemId = fagsystemId,
                        kid = null,
                        utbetalesTilId = fnr.value,
                        utbetalesTilNavn = navn,
                        bilagstype = stubmarkør,
                        forfall = datoBeregnet,
                        feilkonto = false,
                        detaljer = listOf(
                            HistoriskSimuleringsrespons.Detalj(
                                faktiskFraOgMed = måned.fraOgMed,
                                faktiskTilOgMed = måned.tilOgMed,
                                konto = stubmarkør,
                                behandlingskode = stubmarkør,
                                beløp = beløp,
                                trekkVedtakId = stubmarkør,
                                stønadId = null,
                                korrigering = null,
                                tilbakeføring = false,
                                linjeId = "lokal-linje-$måned",
                                sats = beløp,
                                typeSats = "MND",
                                antallSats = BigDecimal.ONE,
                                saksbehandlerId = behandler.navIdent,
                                uføregrad = BigDecimal.ZERO,
                                kravhaverId = null,
                                delytelseId = null,
                                bostedsenhet = stubmarkør,
                                skyldnerId = null,
                                klassekode = fagområde,
                                klassekodeBeskrivelse = "Beregnet beløp i lokal stub",
                                klasseType = stubmarkør,
                                klasseTypeBeskrivelse = "Lokalt testresultat",
                                refunderesOrgNr = null,
                            ),
                        ),
                    ),
                ),
            )
        }
        return HistoriskSimuleringsrespons(
            beregning = HistoriskSimuleringsrespons.Beregning(
                gjelderId = fnr,
                gjelderNavn = navn,
                datoBeregnet = datoBeregnet,
                faggruppe = stubmarkør,
                beløp = perioder.sumOf { periode -> periode.utbetalinger.sumOf { it.detaljer.sumOf { detalj -> detalj.beløp } } },
                perioder = perioder,
            ),
            infomelding = "Lokalt testresultat laget fra beregningen. Ingen forespørsel er sendt til Oppdrag. " +
                "Tidligere utbetalinger, etterbetaling og feilutbetaling er ikke simulert.",
            råRespons = "Lokal stub: ingen respons fra Oppdrag.",
        )
    }
}
