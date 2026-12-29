# Lokal utvikling

## Oppsett

```bash
  colima start
```
Colima trenger kun å startes én gang, dersom både frontend og backend skal kjøres lokalt.

Kjør `./get_started.sh` for å konfigurere opp hooks. Denne setter hook pathen for git lokalt for dette prosjektet.
Nå kan alle git hooks legges inn under `scripts/hooks`.

sjekkliste:

1. ha riktig gradle versjon (kan finnes i `build.gradle.kts` - let etter `gradleVersion =`)
2. ha riktig java versjon (kan finnes i `build.gradle.kts` - let etter `jvmTarget =`)
3. La prosjektet ditt bruke riktig java versjon (høyreklikk prosjektnavn -> `Open module settings` og set riktig java
   versjon)
    - Du kan laste ned java versjon ved bruk av SDKman
4. Ikke ha database porten i bruk av noe annet (hvis du for eksempel lastet ned postgresql via homebrew og startet den)

Får du problemer med Colima, Testcontainers eller embedded Postgres, se [Feilsøking](feilsoking.md).

## Starte applikasjon lokalt

Kan startes lokalt fra `bootstrap/src/main/kotlin/.../Application.kt` sin `fun main(...)`. Krever at `start-dev.sh` skriptet
i [su-se-fremover](https://github.com/navikt/su-se-framover#kj%C3%B8re-lokalt) kjører
Kjør LocalApplicationWithTestdata

Innlogging og bytte av saksbehandlerident lokalt er beskrevet i [Autentisering lokalt](autentisering-lokalt.md).

#### PDF-generering lokalt

Appen lager alle PDF-er med pdf-bygger (`pensjon-pdf-bygger` fra `navikt/pensjonsbrev`). Lokalt bruker
appen en stub som returnerer en tom PDF, med mindre du slår på lokal pdf-bygger:

1. Start containerne: `docker compose up -d`. Det starter Postgres og pdf-bygger.
2. Sett `PDFBYGGER_LOCAL=true` i `.env` i repository-roten. Opprett filen hvis den mangler.
3. Start appen på nytt.

| `PDFBYGGER_LOCAL` | Resultat | Må kjøre |
|---|---|---|
| `false` (standard) | Tom PDF fra `PdfByggerKlientStub` | Ingenting |
| `true` | Ekte PDF fra pdf-bygger | pdf-bygger på `localhost:8082` |

Flagget starter ikke pdf-bygger. Hvis pdf-bygger ikke svarer eller returnerer feil, feiler
PDF-genereringen. Backend-loggen oppgir malen som feilet, og sikkerloggen har detaljene fra pdf-bygger.
Feilmeldingen til frontend er generell.

Hver `PdfInnhold`-type gjøres om til en bestilling i `tilPdfBestilling()` i `PdfByggerService.kt`. Hvis en
type mangler der, logger appen «Aktivert PDF-mal … mangler bygger» og lager ikke PDF.

Imaget til pdf-bygger finnes bare for AMD64, så Colima må kunne emulere AMD64 på Mac med ARM. Taggen i
`docker-compose.yml` skal være den samme som i `PdfByggerMigreringTest`.

I `docker-compose.yml`, under `services.pdf-bygger.environment`, står:

```yaml
JAVA_TOOL_OPTIONS: "-Dio.ktor.development=true"
```

Innstillingen `-Dio.ktor.development=true` aktiverer utviklingsmodus i pdf-bygger og slår av tokenkontrollen.
Det er derfor det falske tokenet
fra `AzureClientStub` kan brukes: Appen sender bestillingen med tokenet til `localhost:8082`, og containeren
lager en ekte PDF uten å validere tokenet. Med tokenkontroll aktivert ville det falske tokenet ikke blitt
godtatt. Du trenger dermed ikke hente et ekte Azure-token for dette lokale kallet. Oppsettet gjelder bare
den lokale pdf-bygger-containeren, ikke autentiseringen i backend eller i dev og produksjon.

Den ekte klienten lokalt er et godkjent avvik fra Kotlin-instruksjonene: `lokal-pdf-bygger-ekte-klient` i
`.github/ai-historikk/avvik.jsonl`.

## Database (Postgres)

Lokal database startes med `docker compose up`

Kjør `./local-db-scripts/resetdb.sh` fra roten av repoet for å nullstille den lokale
databasen. Skriptet sletter databasevolumet og starter containerne på nytt.

Ved lokal oppstart erstatter backend historiske importer og revurderinger med Infotrygd-testdata.
Den fjerner også tilhørende vedtak, utbetalinger og kvitteringer. Hvis en sak med historisk
vedtak også har ordinære utbetalinger, hopper backend over nullstillingen for å bevare
utbetalingshistorikken.

Kopiering av data fra dev og backup/import er beskrevet i [Database](database.md).
