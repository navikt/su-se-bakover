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

## Oppdatere referanse-PDF ved tilsiktet tekstendring

`PdfByggerMigreringTest` sammenligner PDF fra HBS-generatoren og pdf-bygger mot samme forventede ordliste. Ved en tilsiktet tekstendring må begge malene, ordlisten og referanse-PDF-en oppdateres.

Eksemplet under gjelder `innkallingKontrollsamtale`. Kjør terminalkommandoene fra roten av `su-se-bakover`.

### 1. Oppdater malene og forventet tekst

Endre samme tekst i:

- Kotlin-malen i `dokument/domain/src/main/kotlin/dokument/domain/generer/bygger/maler/`.
- HBS-malen i `../su-pdfgen/templates/supdfgen/`.
- Ordlisten i `service/src/test/kotlin/no/nav/su/se/bakover/service/brev/migrerTilPdfBygger/testdata/`.

### 2. Hent JSON fra testdataene

Åpne `PdfByggerMigreringTest.kt` i IntelliJ.

Sett breakpoint på:

```kotlin
val bestilling = requireNotNull(pdfInnhold.tilPdfBestilling())
```

Høyreklikk breakpointet og sett denne betingelsen:

```kotlin
mal.navn == "innkallingKontrollsamtale"
```

Start testmetoden med **Debug**. Docker må kjøre.

Når testen stopper, åpne **Evaluate Expression** og evaluer:

```kotlin
pdfInnhold.toJson()
```

Kopier resultatet til:

```text
service/build/pdf-integrasjon/innkallingKontrollsamtale-input.json
```

Lagre filen. Den skal inneholde JSON-objektet, uten ytre anførselstegn eller escape-tegn som `\"`. Ikke bruk reelle personopplysninger.

### 3. Bygg HBS-generatoren på nytt

HBS-malene kopieres inn i Docker-imaget ved bygging. En kjørende container får derfor ikke tekstendringen automatisk.

Stopp eksisterende su-pdfgen med **Ctrl+C** i terminalen der den kjører. Bygg og start den på nytt:

```sh
bash ../su-pdfgen/run_development.sh
```

La generatoren kjøre. Bruk en annen terminal til neste steg.

### 4. Generer kontroll-PDF fra HBS

Med su-pdfgen klar på port 8081:

```sh
curl --fail --show-error -H 'Content-Type: application/json' --data-binary '@service/build/pdf-integrasjon/innkallingKontrollsamtale-input.json' --output service/build/pdf-integrasjon/innkallingKontrollsamtale-gammel-kontroll.pdf http://localhost:8081/api/v1/genpdf/supdfgen/innkallingKontrollsamtale
```

Åpne kontroll-PDF-en. Kontroller at den tilsiktede teksten er oppdatert, at øvrig innhold er riktig, og at linjebryting og sideskift er leselige.

### 5. Erstatt referansen og kjør testen

Etter vellykket generering og visuell kontroll:

```sh
cp service/build/pdf-integrasjon/innkallingKontrollsamtale-gammel-kontroll.pdf service/src/test/resources/pdfByggerMigreringTest/innkallingKontrollsamtale-gammel.pdf
./gradlew :service:test --tests '*PdfByggerMigreringTest' spotlessCheck
```

Sammenlign også `innkallingKontrollsamtale-gammel.pdf` og `innkallingKontrollsamtale-ny.pdf` i `service/build/pdf-integrasjon/`.

Oppdater referansen bare ved en tilsiktet endring. Ikke kopier PDF-en fra den nye byggeren over HBS-referansen: testen skal fortsatt kontrollere de to generatorene uavhengig.

## Database (Postgres)

Lokal database startes med `docker compose up`

Hvis man ønsker å resette hele databasen og starte fra scratch er det enkleste å slette volumet ved å
kjøre `./resetdb.sh`

Kopiering av data fra dev og backup/import er beskrevet i [Database](database.md).
