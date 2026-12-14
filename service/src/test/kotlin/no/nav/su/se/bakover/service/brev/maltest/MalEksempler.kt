package no.nav.su.se.bakover.service.brev.maltest

import arrow.core.nonEmptyListOf
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.brev.FritekstPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KlageAvvistPdfInnhold
import dokument.domain.generer.bygger.maler.brev.KlageOpprettholdPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingAvsluttPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingForhåndsvarselPdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingInnvilgelsePdfInnhold
import dokument.domain.generer.bygger.maler.brev.RevurderingOpphørPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingAvslagPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingAvvistPdfInnhold
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingInnvilgelsePdfInnhold
import dokument.domain.generer.bygger.maler.brev.TilbakekrevingForhåndsvarselPdfInnhold
import dokument.domain.generer.bygger.maler.brev.TilbakekrevingVedtakPdfInnhold
import dokument.domain.generer.bygger.maler.brev.VedtakVedReguleringPdfInnhold
import dokument.domain.generer.bygger.maler.dokument.KontrollnotatPdfInnhold
import dokument.domain.generer.bygger.maler.dokument.skattegrunnlag.SkattegrunnlagsPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.januar
import no.nav.su.se.bakover.service.brev.maltest.eksempler.avsluttRevurderingPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.avvistSøknadVedtakPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.forhåndsvarselPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.forhåndsvarselTilbakekrevingDødsboPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.forhåndsvarselTilbakekrevingPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.fritekstDokumentPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.innkallingKontrollsamtalePdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.kontrollnotatPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.opphørsvedtakPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.påminnelseOmNyStønadsperiodePdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.revurderingAvInntektPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.skattegrunnlagPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.soknadAlderPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.soknadUførePdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.søknadTrukketPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.vedtakAvslagPdf
import no.nav.su.se.bakover.service.brev.maltest.eksempler.vedtakInnvilgelsePdf
import no.nav.su.se.bakover.test.vurderingerMedKrav
import tilbakekreving.domain.vedtaksbrev.månedsoversiktMedSum
import tilbakekreving.domain.vurdering.Vurdering
import tilbakekreving.domain.vurdering.Vurderinger
import java.time.LocalDate

/**
 * Ett realistisk eksempel per funksjonelt forskjellig variant av hver mal. Generatorene i [variasjoner]
 * tar utgangspunkt i disse. Kompletthetstesten i [MalEgenskapTest] feiler hvis en mal eller en variant mangler.
 */
internal val malEksempler: List<MalEksempel<*>> by lazy {
    listOf(
        malEksempel("Søknad, uføre", soknadUførePdf, saksinfo = { null }, ekstraVarianter = søknadsvarianter(soknadUførePdf)),
        malEksempel("Søknad, alder", soknadAlderPdf, saksinfo = { null }, ekstraVarianter = søknadsvarianter(soknadAlderPdf)),
        malEksempel("Kontrollnotat", kontrollnotatPdf, saksinfo = { null }, KontrollnotatPdfInnhold::fritekst),
        malEksempel("Innvilget søknad", vedtakInnvilgelsePdf, { it.personalia }, SøknadsbehandlingInnvilgelsePdfInnhold::fritekst),
        malEksempel("Avslått søknad", vedtakAvslagPdf, { it.personalia }, SøknadsbehandlingAvslagPdfInnhold::fritekst),
        malEksempel("Trukket søknad", søknadTrukketPdf, { it.personalia }),
        malEksempel("Avvist søknad", avvistSøknadVedtakPdf, { it.personalia }, SøknadsbehandlingAvvistPdfInnhold::fritekst),
        malEksempel("Forhåndsvarsel revurdering", forhåndsvarselPdf, { it.personalia }, RevurderingForhåndsvarselPdfInnhold::fritekst),
        malEksempel("Revurdering av inntekt", revurderingAvInntektPdf, { it.personalia }, RevurderingInnvilgelsePdfInnhold::fritekst),
        malEksempel("Opphørsvedtak", opphørsvedtakPdf, { it.personalia }, RevurderingOpphørPdfInnhold::fritekst),
        malEksempel("Avsluttet revurdering", avsluttRevurderingPdf, { it.personalia }, RevurderingAvsluttPdfInnhold::fritekst),
        malEksempel(
            "Forhåndsvarsel tilbakekreving",
            forhåndsvarselTilbakekrevingPdf,
            { it.personalia },
            TilbakekrevingForhåndsvarselPdfInnhold::fritekst,
            innsendtTekstPåkrevd = true,
        ),
        malEksempel(
            "Forhåndsvarsel tilbakekreving, dødsbo",
            forhåndsvarselTilbakekrevingDødsboPdf,
            { it.personalia },
            TilbakekrevingForhåndsvarselPdfInnhold::fritekst,
            innsendtTekstPåkrevd = true,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, skal betale",
            vedtaksbrevTilbakekreving(skalTilbakekreve = true, dødsbo = false),
            { it.personalia },
            TilbakekrevingVedtakPdfInnhold::fritekst,
            innsendtTekstPåkrevd = true,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, skal ikke betale",
            vedtaksbrevTilbakekreving(skalTilbakekreve = false, dødsbo = false),
            { it.personalia },
            TilbakekrevingVedtakPdfInnhold::fritekst,
            innsendtTekstPåkrevd = true,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, dødsbo",
            vedtaksbrevTilbakekreving(skalTilbakekreve = true, dødsbo = true),
            { it.personalia },
            TilbakekrevingVedtakPdfInnhold::fritekst,
            innsendtTekstPåkrevd = true,
        ),
        malEksempel("Klage oversendt", klageOversendt(dødsbo = false), { it.personalia }, KlageOpprettholdPdfInnhold::fritekst),
        malEksempel("Klage oversendt, dødsbo", klageOversendt(dødsbo = true), { it.personalia }, KlageOpprettholdPdfInnhold::fritekst),
        malEksempel("Klage avvist", klageAvvist(dødsbo = false), { it.personalia }, KlageAvvistPdfInnhold::fritekst),
        malEksempel("Klage avvist, dødsbo", klageAvvist(dødsbo = true), { it.personalia }, KlageAvvistPdfInnhold::fritekst),
        malEksempel("Innkalling til kontrollsamtale", innkallingKontrollsamtalePdf, { it.personalia }),
        malEksempel("Påminnelse om ny stønadsperiode", påminnelseOmNyStønadsperiodePdf, { it.personalia }),
        malEksempel("Fritekstdokument", fritekstDokumentPdf, { it.personalia }, FritekstPdfInnhold::fritekst),
        malEksempel("Skattegrunnlag", skattegrunnlagPdf, saksinfo = { null }, SkattegrunnlagsPdfInnhold::begrunnelse),
        malEksempel("Regulering av aldersfradrag", regulering(), { it.personalia }),
    )
}

internal const val SAKSBEHANDLER = "Saks Behandler"
internal const val ATTESTANT = "Atte Stant"

internal val testpersonalia = PersonaliaPdfInnhold(
    fødselsnummer = "12345678901",
    fornavn = "Tore",
    etternavn = "Strømøy",
    saksnummer = 2021L,
)

internal fun klageOversendt(dødsbo: Boolean): KlageOpprettholdPdfInnhold = KlageOpprettholdPdfInnhold(
    sakstype = Sakstype.ALDER,
    saksnummer = testpersonalia.saksnummer,
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    attestantNavn = ATTESTANT,
    fritekst = "Saken er sendt til klageinstansen.",
    klageDato = LocalDate.of(2021, 12, 20),
    vedtakDato = LocalDate.of(2021, 12, 1),
    dødsbo = dødsbo,
)

internal fun klageAvvist(dødsbo: Boolean): KlageAvvistPdfInnhold = KlageAvvistPdfInnhold(
    sakstype = Sakstype.ALDER,
    saksnummer = testpersonalia.saksnummer,
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    attestantNavn = ATTESTANT,
    fritekst = "Klagen er avvist.",
    dødsbo = dødsbo,
)

private fun vedtaksbrevTilbakekreving(
    skalTilbakekreve: Boolean,
    dødsbo: Boolean,
): TilbakekrevingVedtakPdfInnhold {
    val vurderingerMedKrav = vurderingerMedKrav(
        perioderVurderinger = nonEmptyListOf(
            Vurderinger.Periodevurdering(
                periode = januar(2021),
                vurdering = if (skalTilbakekreve) Vurdering.SkalTilbakekreve else Vurdering.SkalIkkeTilbakekreve,
            ),
        ),
    )
    return TilbakekrevingVedtakPdfInnhold(
        sakstype = Sakstype.UFØRE,
        personalia = testpersonalia,
        saksbehandlerNavn = SAKSBEHANDLER,
        attestantNavn = ATTESTANT,
        fritekst = "Begrunnelse for vedtaket.",
        månedsoversiktMedSum = vurderingerMedKrav.månedsoversiktMedSum(),
        skalTilbakekreve = skalTilbakekreve,
        dødsbo = dødsbo,
        bruttoSkalIkkeTilbakekreveSummert = vurderingerMedKrav.bruttoSkalIkkeTilbakekreveSummert,
    )
}

private fun regulering(): VedtakVedReguleringPdfInnhold = VedtakVedReguleringPdfInnhold(
    sakstype = Sakstype.ALDER,
    fraOgMed = LocalDate.of(2021, 5, 1),
    alderEndretFraOgMed = LocalDate.of(2021, 5, 1),
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    beregningsperioder = revurderingAvInntektPdf.beregningsperioder,
    satsoversikt = revurderingAvInntektPdf.satsoversikt,
    attestantNavn = ATTESTANT,
)
