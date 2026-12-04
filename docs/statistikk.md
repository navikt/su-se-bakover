# Statistikk

## Behandlingsstatistikk

`StatistikkEvent.Behandling` brukes fortsatt som inngang til statistikk som lagres
i databasen. Hendelsene er ikke i seg selv Kafka-meldinger.

`SakStatistikkService.lagre` mapper hendelsen med
`toBehandlingsstatistikkOverordnet` til modellen `SakStatistikk` og lagrer den i
PostgreSQL. Ved behandlingsendringer sendes samme databasekontekst videre, slik at
behandlingen og statistikken kan lagres i samme transaksjon. Tjenesten håndterer
også skjerming av opplysninger for strengt fortrolig adressebeskyttelse (kode 6).

`SakstatistikkTilBigQuery` starter en daglig jobb klokken 01:00, norsk tid.
`SakStatistikkBigQueryServiceImpl` henter radene fra PostgreSQL og sender dem via
`SakStatistikkBigQueryGateway` til BigQuery. Statistikkvisningen har en egen
genereringsjobb, `GenererStatistikkvisningJob`.

## Månedlig stønadsstatistikk

`StønadStatistikkJobServiceImpl` genererer statistikk fra vedtak for en måned og
lagrer resultatet i PostgreSQL. Månedens generering kjøres i én transaksjon.
Usendte rader sendes videre til BigQuery i et eget steg, med markering av hvilke
rader som er sendt.

Driftsendepunktet `/drift/statistikk/stønad/lag` starter generering for en periode
i bakgrunnen og svarer `202 Accepted` før arbeidet er ferdig. Svaret bekrefter at
forespørselen er akseptert, ikke at genereringen er fullført.

## Tidligere Kafka-publisering

Denne kodeversjonen har fjernet `StatistikkEventObserver` og Kafka-produsenten for
sak- og behandlingsstatistikk. Den nye behandlingsstatistikkflyten bruker
`SakStatistikk`, ikke den gamle meldingsmodellen `BehandlingsstatistikkDto`.
`statistikk:application` inneholder fortsatt eldre Kafka-modeller og mappere, samt
tester av funksjonalitet som fortsatt er i bruk. Modulen kan derfor ikke slettes
som en ren fjerning av Kafka-oppsettet.

Topic-manifestene ligger i et eget repository:
https://github.com/navikt/su-topics

Ved kontroll 2. desember 2026 fantes disse i både dev og prod:

| Topic i namespace `supstonad` | Konfigurert lesetilgang i prod |
|---|---|
| `aapen-su-behandling-statistikk-v1` | `ptsak` / `pt-sak-supp-stonad` |
| `aapen-su-sak-statistikk-v1` | `ptsak` / `pt-sak-supp-stonad` |
| `aapen-su-stonad-statistikk-v1` | `dv-team-pensjon` / `dv-team-pensjon-su` |

Rettighetene viser hvem som har tilgang, ikke om de fortsatt leser. Fjerning av
produsentkoden avvikler ikke topicene eller avklarer behovet for historiske data.
Avvikling må avtales med mottakerne før topicene eller data slettes.

Kafka brukes fortsatt til personhendelser, klageinstanshendelser og
institusjonsopphold. Kafka-klientene, Avro-støtten og Kafka-oppsettet i Nais trengs
derfor fortsatt.

## Kodeinnganger

- `domain/src/main/kotlin/no/nav/su/se/bakover/domain/statistikk/SakStatistikk.kt`
- `common/domain/src/main/kotlin/no/nav/su/se/bakover/common/domain/statistikk/SakStatistikk.kt`
- `service/src/main/kotlin/no/nav/su/se/bakover/service/statistikk/`
- `web/src/main/kotlin/no/nav/su/se/bakover/web/StartJobberOgConsumers.kt`
- `web/src/main/kotlin/no/nav/su/se/bakover/web/routes/drift/StønadstatistikkRoute.kt`
