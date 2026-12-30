package no.nav.su.se.bakover.domain.historisk.aldersvedtak

import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.Tidspunkt
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

interface HistoriskAlderProjeksjonRepo {
    fun startProjeksjon(importId: UUID): Tidspunkt

    fun lagreBatch(importId: UUID, startet: Tidspunkt, stønader: List<HistoriskAldersstønad>)

    fun fullførProjeksjon(
        importId: UUID,
        startet: Tidspunkt,
        antallStønader: Int,
        avviksoppsummering: Map<String, Int> = emptyMap(),
        forbehold: Set<String> = emptySet(),
    )

    fun markerFeilet(importId: UUID, startet: Tidspunkt, beskrivelse: String)

    fun markerPågåendeProjeksjonFeilet(eldreEnn: Tidspunkt, beskrivelse: String)

    fun hentProjeksjon(importId: UUID): HistoriskAlderProjeksjonOversikt?

    fun slettProjeksjon(importId: UUID): SlettHistoriskAlderProjeksjonResultat

    fun harSak(personident: String): Boolean

    /**
     * Henter personens vedtaksperioder direkte fra vedtakene i den fullførte projeksjonen.
     */
    fun hentVedtaksperioder(personident: String): List<HistoriskVedtaksperiode>

    /**
     * Henter vedtaket og dets lagrede månedsbeløpsperioder fra den fullførte projeksjonen.
     * Personidenten brukes til tilgangskontroll og skal ikke eksponeres i API-responsen.
     */
    fun hentMånedsbeløpForVedtak(vedtakId: HistoriskVedtakId): HistoriskMånedsbeløpForVedtak
}

data class HistoriskAlderProjeksjonOversikt(
    val importId: UUID,
    val status: HistoriskAlderProjeksjonStatus,
    val antallStønader: Int,
    val avviksoppsummering: Map<String, Int>,
    val forbehold: Set<String>,
    val opprettet: Tidspunkt,
    val fullført: Tidspunkt?,
    val feilbeskrivelse: String?,
)

enum class HistoriskAlderProjeksjonStatus {
    PÅGÅR,
    FULLFØRT,
    FEILET,
}

enum class SlettHistoriskAlderProjeksjonResultat {
    SLETTET,
    IKKE_FUNNET,
    PÅGÅR,
    I_BRUK,
}

class HistoriskImportIkkeFunnetException(
    val importId: UUID,
) : IllegalStateException("Fant ikke historisk import $importId")

class HistoriskImportIkkeKlarException : IllegalStateException("Importen må være fullført og ikke under sletting")

class HistoriskAlderProjeksjonFinnesException : IllegalStateException("Eksisterende historisk aldersprojeksjon må slettes før ny konvertering")

data class HistoriskVedtaksperiode(
    val stønadId: HistoriskStønadId,
    val vedtakId: HistoriskVedtakId,
    val oppdragId: String?,
    val opphørskodeRaw: String?,
    val opphørsgrunn: HistoriskOpphørsgrunn?,
    val fraOgMed: LocalDate?,
    val tilOgMed: LocalDate?,
    val behandlingstypeRaw: String,
    val behandlingstype: HistoriskBehandlingstype?,
    val resultatRaw: String,
    val resultat: HistoriskResultat?,
    val bosituasjonRaw: String?,
    val bosituasjon: HistoriskBosituasjon?,
    val årligYtelsesbeløp: BigDecimal?,
    val revurderingsdato: LocalDate?,
    val registrertTidspunkt: String?,
    val endringskoder: List<String>,
    val saksreferanse: HistoriskSaksreferanse,
    val sendtTilOs: String?,
    val mottattFraOs: String?,
    val godkjentAvOs: String?,
) {
    val sakstype: Sakstype = Sakstype.ALDER
}

data class HistoriskMånedsbeløpForVedtak(
    val vedtakId: HistoriskVedtakId,
    val månedsbeløp: List<HistoriskMånedsbeløpsperiode>,
)

data class HistoriskMånedsbeløpsperiode(
    val linjeId: String?,
    val fraOgMed: LocalDate?,
    val tilOgMed: LocalDate?,
    val sats: BigDecimal,
    val fradrag: BigDecimal,
    val fradragskoder: List<String>,
) {
    val beløp: BigDecimal = sats - fradrag
}

enum class HistoriskBehandlingstype {
    SØKNAD,
    REVURDERING,
    MASKINELL_OMREGNING,
    MANUELL_OMREGNING,
    MANUELL_G_REGULERING,
    MASKINELL_SATSOMREGNING,
    MASKINELL_BEREGNING,
    FLYTTESAK,
    KLAGE,
}
