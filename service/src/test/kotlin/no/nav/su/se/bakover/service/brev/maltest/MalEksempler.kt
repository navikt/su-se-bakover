package no.nav.su.se.bakover.service.brev.maltest

import arrow.core.nonEmptyListOf
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.maler.AvslagSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.AvsluttRevurderingPdfInnhold
import dokument.domain.generer.bygger.maler.AvvistSøknadVedtakPdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselPdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.FritekstPdfInnhold
import dokument.domain.generer.bygger.maler.InnvilgetSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.KlagePdfInnhold
import dokument.domain.generer.bygger.maler.KontrollnotatPdfInnholdNy
import dokument.domain.generer.bygger.maler.OpphørsvedtakPdfInnhold
import dokument.domain.generer.bygger.maler.RevurderingAvInntektPdfInnhold
import dokument.domain.generer.bygger.maler.VedtakVedReguleringPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.skattegrunnlag.SkattegrunnlagsPdfInnhold
import no.nav.su.se.bakover.common.CorrelationId
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.periode.januar
import no.nav.su.se.bakover.domain.brev.command.KlageDokumentCommand
import no.nav.su.se.bakover.domain.brev.jsonRequest.fromBrevCommand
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
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.vurderingerMedKrav
import tilbakekreving.domain.vedtaksbrev.VedtaksbrevTilbakekrevingsbehandlingDokumentCommand
import tilbakekreving.domain.vurdering.Vurdering
import tilbakekreving.domain.vurdering.Vurderinger
import java.time.LocalDate
import java.util.UUID
import tilbakekreving.domain.vedtaksbrev.fromBrevCommand as tilbakekrevingTilPdfInnhold

/**
 * Ett realistisk eksempel per funksjonelt forskjellig variant av hver mal. Generatorene i [variasjoner]
 * tar utgangspunkt i disse. Kompletthetstesten i [MalEgenskapTest] feiler hvis en mal eller en variant mangler.
 */
internal val malEksempler: List<MalEksempel<*>> by lazy {
    listOf(
        malEksempel("Søknad, uføre", soknadUførePdf, saksinfo = { null }, ekstraVarianter = søknadsvarianter(soknadUførePdf)),
        malEksempel("Søknad, alder", soknadAlderPdf, saksinfo = { null }, ekstraVarianter = søknadsvarianter(soknadAlderPdf)),
        malEksempel("Kontrollnotat", kontrollnotatPdf, saksinfo = { null }, KontrollnotatPdfInnholdNy::fritekst),
        malEksempel("Innvilget søknad", vedtakInnvilgelsePdf, { it.personalia }, InnvilgetSøknadsbehandlingPdfInnhold::fritekst),
        malEksempel("Avslått søknad", vedtakAvslagPdf, { it.personalia }, AvslagSøknadsbehandlingPdfInnhold::fritekst),
        malEksempel("Trukket søknad", søknadTrukketPdf, { it.personalia }),
        malEksempel("Avvist søknad", avvistSøknadVedtakPdf, { it.personalia }, AvvistSøknadVedtakPdfInnhold::fritekst),
        malEksempel("Forhåndsvarsel revurdering", forhåndsvarselPdf, { it.personalia }, ForhåndsvarselPdfInnhold::fritekst),
        malEksempel("Revurdering av inntekt", revurderingAvInntektPdf, { it.personalia }, RevurderingAvInntektPdfInnhold::fritekst),
        malEksempel("Opphørsvedtak", opphørsvedtakPdf, { it.personalia }, OpphørsvedtakPdfInnhold::fritekst),
        malEksempel("Avsluttet revurdering", avsluttRevurderingPdf, { it.personalia }, AvsluttRevurderingPdfInnhold::fritekst),
        malEksempel(
            "Forhåndsvarsel tilbakekreving",
            forhåndsvarselTilbakekrevingPdf,
            { it.personalia },
            ForhåndsvarselTilbakekrevingPdfInnhold::fritekst,
        ),
        malEksempel(
            "Forhåndsvarsel tilbakekreving, dødsbo",
            forhåndsvarselTilbakekrevingDødsboPdf,
            { it.personalia },
            ForhåndsvarselTilbakekrevingPdfInnhold::fritekst,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, skal betale",
            vedtaksbrevTilbakekreving(skalTilbakekreve = true, dødsbo = false),
            { it.personalia },
            VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::fritekst,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, skal ikke betale",
            vedtaksbrevTilbakekreving(skalTilbakekreve = false, dødsbo = false),
            { it.personalia },
            VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::fritekst,
        ),
        malEksempel(
            "Vedtaksbrev tilbakekreving, dødsbo",
            vedtaksbrevTilbakekreving(skalTilbakekreve = true, dødsbo = true),
            { it.personalia },
            VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::fritekst,
        ),
        malEksempel("Klage oversendt", klageOversendt(dødsbo = false), { it.personalia }, KlagePdfInnhold.Oppretthold::fritekst),
        malEksempel("Klage oversendt, dødsbo", klageOversendt(dødsbo = true), { it.personalia }, KlagePdfInnhold.Oppretthold::fritekst),
        malEksempel("Klage avvist", klageAvvist(dødsbo = false), { it.personalia }, KlagePdfInnhold.Avvist::fritekst),
        malEksempel("Klage avvist, dødsbo", klageAvvist(dødsbo = true), { it.personalia }, KlagePdfInnhold.Avvist::fritekst),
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
    dato = "01.01.2021",
    fødselsnummer = "12345678901",
    fornavn = "Tore",
    etternavn = "Strømøy",
    saksnummer = 2021L,
)

internal fun klageOversendt(dødsbo: Boolean): KlagePdfInnhold.Oppretthold =
    KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring(
        fødselsnummer = Fnr(testpersonalia.fødselsnummer),
        saksnummer = Saksnummer(testpersonalia.saksnummer),
        sakstype = Sakstype.ALDER,
        saksbehandler = NavIdentBruker.Saksbehandler(SAKSBEHANDLER),
        attestant = null,
        fritekst = "Saken er sendt til klageinstansen.",
        klageDato = LocalDate.of(2021, 12, 20),
        vedtaksbrevDato = LocalDate.of(2021, 12, 1),
        dødsbo = dødsbo,
    ).fromBrevCommand(
        personalia = testpersonalia,
        saksbehandlerNavn = SAKSBEHANDLER,
        attestantNavn = ATTESTANT,
    )

internal fun klageAvvist(dødsbo: Boolean): KlagePdfInnhold.Avvist = KlageDokumentCommand.Avvist(
    fødselsnummer = Fnr(testpersonalia.fødselsnummer),
    saksnummer = Saksnummer(testpersonalia.saksnummer),
    sakstype = Sakstype.ALDER,
    saksbehandler = NavIdentBruker.Saksbehandler(SAKSBEHANDLER),
    attestant = null,
    fritekst = "Klagen er avvist.",
    dødsbo = dødsbo,
).fromBrevCommand(
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    attestantNavn = ATTESTANT,
)

private fun vedtaksbrevTilbakekreving(
    skalTilbakekreve: Boolean,
    dødsbo: Boolean,
): VedtaksbrevTilbakekrevingsbehandlingPdfInnhold = VedtaksbrevTilbakekrevingsbehandlingDokumentCommand(
    fødselsnummer = Fnr(testpersonalia.fødselsnummer),
    saksnummer = Saksnummer(testpersonalia.saksnummer),
    correlationId = CorrelationId.generate(),
    sakId = UUID.randomUUID(),
    sakstype = Sakstype.UFØRE,
    saksbehandler = NavIdentBruker.Saksbehandler(SAKSBEHANDLER),
    attestant = NavIdentBruker.Attestant(ATTESTANT),
    fritekst = "Begrunnelse for vedtaket.",
    vurderingerMedKrav = vurderingerMedKrav(
        perioderVurderinger = nonEmptyListOf(
            Vurderinger.Periodevurdering(
                periode = januar(2021),
                vurdering = if (skalTilbakekreve) Vurdering.SkalTilbakekreve else Vurdering.SkalIkkeTilbakekreve,
            ),
        ),
    ),
    skalTilbakekreve = skalTilbakekreve,
    dødsbo = dødsbo,
).tilbakekrevingTilPdfInnhold(
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    attestantNavn = ATTESTANT,
    clock = fixedClock,
)

private fun regulering(): VedtakVedReguleringPdfInnhold = VedtakVedReguleringPdfInnhold(
    sakstype = Sakstype.ALDER,
    fraOgMed = "01.05.2021",
    alderEndretFraOgMed = "april 2021",
    personalia = testpersonalia,
    saksbehandlerNavn = SAKSBEHANDLER,
    beregningsperioder = revurderingAvInntektPdf.beregningsperioder,
    satsoversikt = revurderingAvInntektPdf.satsoversikt,
    attestantNavn = ATTESTANT,
)
