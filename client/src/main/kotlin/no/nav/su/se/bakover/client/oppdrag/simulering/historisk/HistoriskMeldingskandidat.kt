package no.nav.su.se.bakover.client.oppdrag.simulering.historisk

import no.nav.su.se.bakover.client.oppdrag.utbetaling.UtbetalingRequest
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.infrastructure.xml.xmlMapper
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurdertMånedsresultat
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskInfotrygdOppdragsgrunnlag
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskOpphørsforespørsel
import no.nav.su.se.bakover.domain.historisk.revurdering.utbetaling.HistoriskSimuleringsforespørsel
import økonomi.domain.avstemming.Avstemmingsnøkkel
import økonomi.domain.utbetaling.Utbetaling
import økonomi.domain.utbetaling.Utbetalingsrequest
import java.math.BigDecimal

internal fun UtbetalingRequest.OppdragRequest.tilBetalingsmelding(): Utbetalingsrequest =
    Utbetalingsrequest(
        xmlMapper.writeValueAsString(UtbetalingRequest(copy(kodeAksjon = UtbetalingRequest.KodeAksjon.UTBETALING))),
    )

// Kandidat for utprøving, ikke en verifisert kontrakt om periodeeffekt eller kobling til SU-linjer.
// TODO:SOS vedta rev rev: Denne kandidaten gjelder første korrigering av Infotrygd-måneder. Neste revurdering av vårt
// vedtak må bruke en melding bygget fra lagrede SU-linjer og korrekte linjereferanser, uten nytt Infotrygd-opphør.
internal fun HistoriskSimuleringsforespørsel.byggMeldingskandidat(tidspunkt: Tidspunkt) = run {
    var forrigeErstatningslinjeId: UUID30? = null
    val erstatningslinjer = grunnlag.månedsresultater.filterValues {
        it is HistoriskInfotrygdRevurdertMånedsresultat.Ytelse
    }.mapValues {
        val linjeId = UUID30.randomUUID()
        HistoriskErstatningslinjevalg(
            id = linjeId,
            refDelytelseId = forrigeErstatningslinjeId.takeUnless { harEksisterendeSuOppdrag },
        ).also { forrigeErstatningslinjeId = linjeId }
    }
    byggHistoriskInfotrygdOppdragRequest(
        grunnlag = grunnlag,
        saksnummer = saksnummer,
        fnr = fnr,
        utbetalingId = UUID30.randomUUID(),
        attestant = saksbehandler,
        avstemmingsnøkkel = Avstemmingsnøkkel(tidspunkt),
        kjøreplan = UtbetalingRequest.Oppdragslinje.Kjøreplan.NEI,
        format = UverifisertHistoriskOppdragsformat(
            kodeEndring = if (harEksisterendeSuOppdrag) {
                UtbetalingRequest.KodeEndring.ENDRING
            } else {
                UtbetalingRequest.KodeEndring.NY
            },
            opphørslinjer = grunnlag.byggInfotrygdOpphørslinjer(),
            erstatningslinjer = erstatningslinjer,
        ),
    )
}

internal fun byggHistoriskMeldingMedFortsattYtelse(
    grunnlag: HistoriskInfotrygdOppdragsgrunnlag,
    utbetaling: Utbetaling.UtbetalingForSimulering,
) = byggHistoriskInfotrygdOppdragRequest(
    grunnlag = grunnlag,
    saksnummer = utbetaling.saksnummer,
    fnr = utbetaling.fnr,
    utbetalingId = utbetaling.id,
    attestant = utbetaling.behandler,
    avstemmingsnøkkel = utbetaling.avstemmingsnøkkel,
    kjøreplan = UtbetalingRequest.Oppdragslinje.Kjøreplan.NEI,
    format = UverifisertHistoriskOppdragsformat(
        kodeEndring = UtbetalingRequest.KodeEndring.NY,
        opphørslinjer = grunnlag.byggInfotrygdOpphørslinjer(),
        erstatningslinjer = utbetaling.utbetalingslinjer.associate { linje ->
            grunnlag.periode.måneder().single { it == linje.periode } to
                HistoriskErstatningslinjevalg(linje.id, linje.forrigeUtbetalingslinjeId)
        },
    ),
)

internal fun byggHistoriskOpphørsmelding(
    forespørsel: HistoriskOpphørsforespørsel,
) = byggHistoriskInfotrygdOppdragRequest(
    grunnlag = forespørsel.grunnlag,
    saksnummer = forespørsel.saksnummer,
    fnr = forespørsel.fnr,
    utbetalingId = forespørsel.utbetalingId,
    attestant = forespørsel.attestant,
    avstemmingsnøkkel = forespørsel.avstemmingsnøkkel,
    kjøreplan = UtbetalingRequest.Oppdragslinje.Kjøreplan.NEI,
    format = UverifisertHistoriskOppdragsformat(
        kodeEndring = UtbetalingRequest.KodeEndring.NY,
        opphørslinjer = forespørsel.grunnlag.byggInfotrygdOpphørslinjer(),
        erstatningslinjer = emptyMap(),
    ),
)

private fun HistoriskInfotrygdOppdragsgrunnlag.byggInfotrygdOpphørslinjer() =
    periode.måneder().associateWith { måned ->
        UverifisertInfotrygdOpphørslinje(
            id = UUID30.randomUUID(),
            kodeEndringLinje = UtbetalingRequest.Oppdragslinje.KodeEndringLinje.NY,
            vedtaksperiode = måned,
            sats = BigDecimal.ZERO,
        )
    }
