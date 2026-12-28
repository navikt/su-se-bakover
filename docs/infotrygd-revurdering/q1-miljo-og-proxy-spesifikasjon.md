# Q1-miljø og egen Oppdrag-proxy

`su-se-bakover-q1` er testmiljøet for historisk Infotrygd. Det har egen database
og er konfigurert mot Oppdrag og Persondataløsningen (PDL) i Q1.
Oppsettet nedenfor er kontrollert mot manifestene. En oppføring i et manifest
bekrefter ikke at konfigurasjonen er rullet ut eller at et kall fungerer.

Historisk iverksettelse er aktivert i Q1 med `HISTORISK_IVERKSETTELSE_AKTIV`.
[Utbetalingsspesifikasjonen](historisk-utbetaling-spesifikasjon.md#utprøving-i-q1)
beskriver hva som er prøvd, og hva som gjenstår før produksjon.

## Mål og avgrensning

Utprøvingen omfatter import, oppslag, revurdering, simulering, utbetaling og brev.
Tilbakekrevingsbehandling, pensjon, arbeidsavklaringspenger, skatteoppslag og klage
ligger utenfor. Q1 gjenbruker felles testtjenester for blant annet skjerming,
kodeverk, kontaktregister og PDF-generering.

## Bekreftet historikk for økonomi

Backend brukte tidligere disse q1-innstillingene:

| Innstilling | Historisk q1-verdi |
| --- | --- |
| Direkte simulering, tidligere `SIMULERING_URL` | `https://cics-q1.adeo.no/oppdrag/simulerFpServiceWSBinding` |
| Tilbakekreving, `TILBAKEKREVING_URL` | `https://cics-q1.adeo.no/oppdrag/K231CW80` |
| `MQ_QUEUE_MANAGER` | `MQLS02` |
| `MQ_HOSTNAME` | `b27apvl220.preprod.local` |
| `MQ_PORT` | `1413` |
| `MQ_CHANNEL` | `Q1_SU_SE_BAKOVER` |
| `MQ_SEND_QUEUE_UTBETALING` | `QA.Q1_231.OB04_OPPDRAG_XML` |
| `MQ_REPLY_TO` | `QA.Q1_SU_SE_BAKOVER.OPPDRAG_KVITTERING` |
| `MQ_SEND_QUEUE_AVSTEMMING` | `queue:///QA.Q1_234.OB29_AVSTEMMING_XML?targetClient=1` |
| `MQ_TILBAKEKREVING_MOTTAK` | `QA.Q1_SU_SE_BAKOVER.OPPDRAG_KRAVGRUNNLAG` |

Det gamle FSS-manifestet ble fjernet 14. januar 2026. Konfigurasjonen for direkte
simulering fra backend ble fjernet 15. januar. Vi skal ikke gjeninnføre denne
klienten; dagens backend bruker proxyen.

Begge endringene til q2 ble merget 2. november 2026:

- Backend-endringen byttet MQ-kanal, utbetalingskø, kvitteringskø, avstemming og
  kravgrunnlagskø i ordinært dev-oppsett fra q1 til q2. Eget
  `.nais/dev-gcp-q1.yaml` har fortsatt q1-verdiene.
- Proxy-endringen byttet både simulering og tilbakekreving fra `cics-q1` til
  `cics-q2`.

Historikken dokumenterer konfigurasjonen, ikke at endepunktene og køene fortsatt
er operative eller at servicebrukeren har nødvendige rettigheter.

Kilder:

https://github.com/navikt/su-se-bakover/pull/3078

https://github.com/navikt/supstonad-proxy-fss/pull/28

https://github.com/navikt/su-se-bakover/commit/f3aec49c6d3d89d73b802939914c852ad36ef0c9

https://github.com/navikt/su-se-bakover/commit/6de67e0ea1b98624804f131245e315d1826e3880

## Oppdrag-proxy i Q1

Vi bruker samme proxykode og image-format, men en separat Nais-applikasjon med
egen identitet og konfigurasjon. Det trengs ikke en fork av proxyproduktet eller
en alternativ SOAP-klient i backend.

```text
su-se-bakover-q1 i dev-gcp
  | Entra-token for q1-proxyen
  v
supstonad-proxy-q1 i dev-fss
  | eksisterende SOAP- og tokenutveksling
  v
Oppdrag q1

su-se-bakover i dev-gcp
  v
supstonad-proxy i dev-fss
  v
Oppdrag q2, uendret
```

### Identitet og konfigurasjon

| Felt | Konfigurert verdi |
| --- | --- |
| Repository | `navikt/supstonad-proxy-fss` |
| Nais-applikasjon | `supstonad-proxy-q1` |
| Cluster og namespace | `dev-fss`, `supstonad` |
| Manifest | `.nais/dev-q1.yaml` |
| Ingress | `https://supstonad-proxy-q1.dev-fss-pub.nais.io` |
| Backendens `SUPSTONAD_PROXY_CLIENT_ID` | `api://dev-fss.supstonad.supstonad-proxy-q1` |
| `SIMULERING_OPPDRAG_URL` | `https://cics-q1.adeo.no/oppdrag/simulerFpServiceWSBinding` |
| `TILBAKEKREVING_URL` | `https://cics-q1.adeo.no/oppdrag/K231CW80` |

Q1-proxyens manifest gir `su-se-bakover-q1` i `supstonad` på `dev-gcp` inngående
tilgang. Proxyen validerer token mot sin egen klient-ID, som
`application.conf` leser fra `AZURE_APP_CLIENT_ID`.

`Config.kt` krever `TILBAKEKREVING_URL` ved oppstart selv om første leveranse bare
tester simulering. Den må derfor peke på q1, aldri q2. At verdien er satt,
betyr ikke at tilbakekrevingsbehandling er ferdig eller godkjent for testing.
Eksisterende proxy eksponerer også tilbakekrevingsfunksjoner; en eventuell
ytterligere ruteavgrensning må besluttes eksplisitt og er ikke implementert her.

### Utrulling

Proxy-repoet har en egen workflow, `.github/workflows/deploy-proxy-q1.yml`, som
ruller ut `.nais/dev-q1.yaml` til `dev-fss` uavhengig av den ordinære proxyen.

Kilde for dagens konfigurasjon og deploymønster:

https://github.com/navikt/supstonad-proxy-fss/blob/main/.nais/dev-q1.yaml

https://github.com/navikt/supstonad-proxy-fss/blob/main/.github/workflows/deploy-proxy-q1.yml

https://github.com/navikt/supstonad-proxy-fss/blob/main/server/src/main/kotlin/Config.kt

https://github.com/navikt/supstonad-proxy-fss/blob/main/server/src/main/resources/application.conf

## Backendens Q1-manifest

Disse koblingene står i `.nais/dev-gcp-q1.yaml`:

| Konfigurasjon | Konfigurert mål |
| --- | --- |
| `SUPSTONAD_PROXY_URL` | `https://supstonad-proxy-q1.dev-fss-pub.nais.io` |
| `SUPSTONAD_PROXY_CLIENT_ID` | `api://dev-fss.supstonad.supstonad-proxy-q1` |
| `PDL_URL` | `https://pdl-api-q1.dev-fss-pub.nais.io` |
| `PDL_CLIENT_ID` | `api://dev-fss.pdl.pdl-api-q1` |
| `DOKARKIV_URL` | `https://dokarkiv.dev-fss-pub.nais.io` |
| `DOKARKIV_CLIENT_ID` | `api://dev-fss.teamdokumenthandtering.dokarkiv-q1` |
| `SAF_URL` | `https://saf.dev-fss-pub.nais.io` |
| `SAF_CLIENT_ID` | `api://dev-fss.teamdokumenthandtering.saf-q1` |
| `DOKDIST_URL` | `https://dokdistfordeling-q1.dev-fss-pub.nais.io` |
| `DOKDIST_CLIENT_ID` | `api://dev-fss.teamdokumenthandtering.dokdistfordeling-q1` |
| `KODEVERK_URL` | `http://kodeverk-api.team-rocket` |
| `REGOPPSLAG_URL` | `https://regoppslag-q1.intern.dev.nav.no` |

Dokarkiv og dokumentoppslaget i SAF bruker Q1 selv om vertsnavnene
mangler Q1-suffiks. Sjekk tjenestens konfigurasjon og klient-ID, ikke bare
vertsnavnet. Kodeverk bruker samme tjeneste som ordinært utviklingsmiljø.

Ved endring av en integrasjon må utgående applikasjonsregler og tillatte
vertsnavn følge samme miljø. Ikke bruk Q2 som reserve for Q1-integrasjoner.

Selv om en funksjon ligger utenfor utprøvingen, kan klienter eller
bakgrunnsjobber trenge konfigurasjonen. Sjekk det før du fjerner innstillinger
eller tilganger.

## Tilganger hos tjenesteeierne

Alle nye forespørsler skal gjelde bare denne kalleren og bare test:

```yaml
- application: su-se-bakover-q1
  namespace: supstonad
  cluster: dev-gcp
```

Eksisterende tillatelser til `su-se-bakover` skal beholdes. Vi ber ikke om
produksjonstilgang eller utvidede personrettigheter som en del av miljøoppsettet.
Rolle- og persontilgang gjelder fortsatt.

Tabellen beskriver hvordan tilganger sjekkes eller bestilles ved behov. Den er
ikke en liste over utestående bestillinger.

| Tjeneste | Mål og mekanisme | Status eller fremgangsmåte |
| --- | --- | --- |
| PDL | `pdl-api-q1`, applikasjonstoken og token på vegne av saksbehandler | Q1-manifestet hos PDL har en inngående regel for `su-se-bakover-q1`. Bekreft at oppslag fungerer med begge tokentypene i testmiljøet. Aldersoppslag bruker behandlingsnummer `B237`. |
| Dokarkiv | `dokarkiv-q1`, applikasjonstoken | README ber andre team lage PR i miljøets konfigurasjonsfil. Legg til kalleren i `AZURE_IAC_RULES` i `nais/q1-config.json`. Ikke endre REST-STS-listen for Entra-kall. |
| SAF | `saf-q1`, applikasjonstoken og token på vegne av saksbehandler | README ber om PR med nytt innslag i `AZURE_IAC_RULES` i `nais/q1-config.json`. Avklar nødvendige temaroller; ikke kopier brede roller fra andre konsumenter. |
| Dokdistfordeling | `dokdistfordeling-q1`, applikasjonstoken | README ber om issue for henvendelser. Be om preautorisering av kalleren i q1. Q1-konfigurasjonen bruker `ENTRA_ID_PREAUTH`. |
| Skjerming | Felles `skjermede-personer-pip` i dev-gcp | Avklar eventuell tilgang med tjenesteeier. |
| Kodeverk | Felles `kodeverk-api` i dev-gcp | Avklar eventuell tilgang med Team Rocket. |
| Kontaktregister | Felles `digdir-krr-proxy` i dev-gcp | README ber uttrykkelig om issue med malen `pre-authorize-applikasjon.md`, caller-identitet og lenke til behandlingskatalogen. |
| Microsoft Graph | Eksisterende Graph-tjeneste, applikasjonstoken | Kontroller q1-appens nødvendige rettigheter for navneoppslag til brev. Dette er ikke et nytt q1/q2-miljø eller en vanlig Nais-allowlist. |

Kilde for inngående tilgang til PDL:

https://github.com/navikt/pdl/blob/f4b9b154df22629582c32f77c1f9ab24218a7d09/.nais/dev-fss/apps/api-q1.yaml#L581-L583

Oppdrag-proxyen er vår egen applikasjon og håndteres i teamet uten eksterne
tilgangsforespørsler. Proxyoppsettet er beskrevet over.

PDF lages med `pensjon-pdf-bygger` i namespace `pensjonsbrev` i dev-gcp, som eies av
et annet team. `.nais/dev-gcp-q1.yaml` har allerede utgående regel, `PDFBYGGER_URL`
og `PDFBYGGER_CLIENT_ID`. Klienten sender systemtoken fra Entra ID med denne
audiencen. `su-se-bakover-q1` må derfor også ha inngående tilgang i
`pensjon-pdf-bygger` sitt manifest. Det er ikke kontrollert om tilgangen finnes.
Spør eierteamet om den mangler.

Historikktjenesten tillater allerede `su-se-bakover-q1` med eksplisitte
tabellroller. Den trenger ingen ny caller-oppføring ut fra dagens manifest.
Oppgave tas bare med hvis den valgte historiske arbeidsflyten faktisk bruker
oppgavefunksjoner.

Følg bestillingsmåten til tjenesteeieren. Ikke opprett både en sak og en pull
request for samme tilgang hvis én av delene er nok.

Kontaktregisterets eksisterende SU-forespørsel inneholder formålslenken som kan
brukes som utgangspunkt. Den gir ikke automatisk tilgang til q1-appen:

https://github.com/navikt/digdir-krr/issues/1243

https://behandlingskatalog.intern.nav.no/process/purpose/SUPPLERENDESTOENAD

Bidrags- og tilgangsveiledninger:

https://github.com/navikt/dokarkiv/blob/master/README.md

https://github.com/navikt/saf/blob/master/README.md

https://github.com/navikt/dokdistfordeling/blob/master/README.md

https://github.com/navikt/digdir-krr/blob/main/README.md

https://github.com/navikt/digdir-krr/blob/main/.github/ISSUE_TEMPLATE/pre-authorize-applikasjon.md

https://github.com/navikt/pdl/blob/master/readme.md

https://github.com/navikt/skjerming/blob/main/README.md

https://github.com/navikt/felleskodeverk/blob/main/README.md

## Kontroll etter utrulling

Bruk testpersoner med sammenhengende data i historikk, PDL Q1 og Oppdrag Q1.
Kontroller at frontend bruker Q1-backenden. Test simulering før iverksettelse.
Før reduksjoner prøves, avklar hvor eventuelle kravgrunnlag sendes og hvem som
følger dem opp.

Kontroller følgende når en endring berører flyten:

- Q1-proxyen er klar, og faktisk simulering går til Oppdrag q1.
- Ordinær proxy og q2-simulering er uendret.
- Riktig q1-backend kan kalle proxyen; manglende eller feil audience avvises.
- PDL-oppslag virker både med brukertilgang og med applikasjonstoken for brev.
- PDF-generering og oppslag av saksbehandlernavn fungerer.
- Et testbrev journalføres og kan leses i q1-dokumentmiljøet.
- Distribusjon bruker samme q1-journalpost og avtalt testmottaker.
- Ved utbetaling i Q1 går oppdraget til Oppdrag Q1, og kvitteringen knyttes til
  riktig utbetaling i Q1-databasen.

Følg applikasjonenes egne etiketter i logger, metrikker og alarmer. Overvåk
autentiseringsfeil, tekniske simuleringsfeil, feilede kvitteringer og dokumentjobber
som ikke blir ferdige. Køansvarlig må kunne oppdage opphopning på q1-køene.
Ikke legg persondata eller rå SOAP-/MQ-meldinger i ordinær logg, issues eller PR-er.

## Rollback

Ved feil stoppes videre testing med sideeffekter. Behold q2 uendret. Rull
q1-proxyen tilbake til en kjent fungerende q1-versjon hvis en slik finnes; ellers
stopp q1-proxyen til feilen er rettet. Ikke bruk q2 som automatisk reserve.

En rollback kan ikke trekke tilbake utbetalinger eller distribusjonsbestillinger
som allerede er sendt. Disse må følges opp med de aktuelle tjenesteeierne.
Tilgangsoppføringer kan fjernes separat uten å endre eksisterende konsumenters
tilgang.
