## Oversikt: `BrevCommand` → `PdfInnhold` → mal

**Signatur:** S = saksbehandler, S+A = saksbehandler og attestant, – = uten signatur.

### Brev (`PdfInnhold.Brev`)

| Område | `BrevCommand`                                             | `PdfInnhold`                                    | Mal (fil · lambda)                                                                        | Signatur | Dokumenttype · `Brevtype` |
|---|-----------------------------------------------------------|-------------------------------------------------|-------------------------------------------------------------------------------------------|---|---|
| Søknadsbehandling | `SøknadsbehandlingBrevCommand.Innvilgelse`                | `SøknadsbehandlingInnvilgelsePdfInnhold`        | `brev/SøknadsbehandlingInnvilgelseMal.kt` · `vedtakInnvilgelse`                           | S+A | Vedtak · `VEDTAK` |
| Søknadsbehandling | `SøknadsbehandlingBrevCommand.Avslag`                     | `SøknadsbehandlingAvslagPdfInnhold`             | `brev/SøknadsbehandlingAvslagMal.kt` · `vedtakAvslag`                                     | S+A | Vedtak · `VEDTAK` |
| Søknadsbehandling | `SøknadsbehandlingAvvistBrevCommand`                      | `SøknadsbehandlingAvvistPdfInnhold`             | `brev/SøknadsbehandlingAvvistMal.kt` · `avvistSøknadVedtak`                               | S | Vedtak · `FRITEKST_VEDTAK` |
| Søknadsbehandling | `SøknadsbehandlingTrukketBrevCommand`                     | `SøknadsbehandlingTrukketPdfInnhold`            | `brev/SøknadsbehandlingTrukketMal.kt` · `søknadTrukket`                                   | S | Informasjon annet · `SØKNAD_TRUKKET` |
| Revurdering | `RevurderingIverksettBrevCommand.Endring`                 | `RevurderingEndringPdfInnhold`                  | `brev/RevurderingEndringMal.kt` · `vedtakRevurdering`                                | S+A | Vedtak · `VEDTAK` |
| Revurdering | `RevurderingIverksettBrevCommand.Opphør`                  | `RevurderingOpphørPdfInnhold`                   | `brev/RevurderingOpphørMal.kt` · `opphørsvedtak`                                          | S+A | Vedtak · `VEDTAK` |
| Revurdering | `RevurderingForhåndsvarselBrevCommand`                    | `RevurderingForhåndsvarselPdfInnhold`           | `brev/RevurderingForhåndsvarselMal.kt` · `forhåndsvarselVedRevurdering`                   | S | Informasjon viktig · `FORHANDSVARSEL` |
| Revurdering | `RevurderingAvsluttBrevCommand`                           | `RevurderingAvsluttPdfInnhold`                  | `brev/RevurderingAvsluttMal.kt` · `avsluttRevurdering`                                    | S | Informasjon annet · `REVURDERING_AVSLUTTET` |
| Revurdering (historisk Infotrygd) | `HistoriskInfotrygdRevurderingDokumentCommand.Inntekt` | `RevurderingInnvilgelsePdfInnhold` *(gjenbruk)* | `brev/RevurderingInnvilgelseMal.kt` · `revurderingInnvilgelse`                            | S+A | Vedtak · `VEDTAK` |
| Revurdering (historisk Infotrygd) | `HistoriskInfotrygdRevurderingDokumentCommand.Opphør`  | `RevurderingOpphørPdfInnhold` *(gjenbruk)*      | `brev/RevurderingOpphørMal.kt` · `opphørsvedtak`                                          | S+A | Vedtak · `VEDTAK` |
| Klage | `KlageBrevCommand.OpprettholdEllerDelvisOmgjøring`        | `KlageOpprettholdPdfInnhold`                    | `brev/KlageOpprettholdMal.kt` · `sendtTilKlageinstans`                                    | S+A | Informasjon annet · `OVERSENDELSE_KA` |
| Klage | `KlageBrevCommand.Avvist`                                 | `KlageAvvistPdfInnhold`                         | `brev/KlageAvvistMal.kt` · `avvistKlage`                                                  | S+A | Vedtak · `VEDTAK` |
| Tilbakekreving | `TilbakekrevingForhåndsvarselBrevCommand`                 | `TilbakekrevingForhåndsvarselPdfInnhold`        | `brev/TilbakekrevingForhåndsvarselMal.kt` · `forhåndsvarselTilbakekreving`                | S | Informasjon viktig · `FORHANDSVARSEL` |
| Tilbakekreving | `TilbakekrevingVedtakBrevCommand`                         | `TilbakekrevingVedtakPdfInnhold`                | `brev/TilbakekrevingVedtakMal.kt` · `vedtaksbrevTilbakekrevingsbehandling`                | S+A | Vedtak · `VEDTAK` |
| Kontrollsamtale | `KontrollsamtaleInnkallingBrevCommand`                    | `KontrollsamtaleInnkallingPdfInnhold`           | `brev/KontrollsamtaleInnkallingMal.kt` · `innkallingKontrollsamtale`                      | – | Informasjon viktig · `INNKALLING_KONTROLLSAMTALE` |
| Stønadsperiode | `PåminnelseNyStønadsperiodeDokumentCommand`            | `PåminnelseNyStønadsperiodePdfInnhold`          | `brev/PåminnelseNyStønadsperiodeMal.kt` · `påminnelseOmNyStønadsperiode`                  | – | Informasjon viktig · `PÅMINNELSE_NY_STØNADSPERIODE` |
| Regulering | `ReguleringGyldiggjøringBrevCommand`                      | `VedtakVedReguleringPdfInnhold`              | `brev/VedtaksbrevReguleringAldersfradragMal.kt` · `vedtaksbrevReguleringAldersfradrag` | S+A | Vedtak · `VEDTAK` |
| Fritekst | `FritekstBrevCommand`                                     | `FritekstPdfInnhold`                            | `brev/FritekstBrevMal.kt` · `fritekstDokument`                                            | S | Etter `distribusjonstype`: Vedtak · `FRITEKST_VEDTAK` / Viktig · `FRITEKST_VIKTIG` / Annet · `FRITEKST_ANNET` |

### Dokumenter uten `BrevCommand` (`PdfInnhold`, ikke `Brev`)

| Område | `PdfInnhold` | Lages av | Mal (fil · lambda) |
|---|---|---|---|
| Søknad | `SøknadPdfInnhold` | `lagSøknadPdfInnhold(...)` i `SøknadPdfInnhold.kt`, kalt fra `SøknadServiceImpl` | `dokument/SøknadMal.kt` · `soknad` |
| Kontrollnotat | `KontrollnotatPdfInnhold` | `KontrollsamtaleNotatTilPdfInnhold.kt` | `dokument/KontrollnotatMal.kt` · `kontrollnotat` |
| Skattegrunnlag | `SkattegrunnlagsPdfInnhold` | `client/pdf/SkattegrunnlagsPdfInnhold.kt` | `dokument/skattegrunnlag/SkattegrunnlagMal.kt` · `skattegrunnlag` |
