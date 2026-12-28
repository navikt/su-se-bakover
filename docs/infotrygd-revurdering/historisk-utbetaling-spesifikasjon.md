# Utbetaling ved historisk revurdering

Status: Iverksettelse støtter etterbetaling, reduksjon med fortsatt ytelse og rent opphør for utprøving i Q1.
Det gjelder bare måneder som har Infotrygd som kilde, på saker uten tidligere oppdrag fra SU-appen.
Produksjon er sperret. Virkningen av reduksjon og rent opphør, og koblingen til eventuelt kravgrunnlag,
må bekreftes i Q1.

## Iverksettelse i Q1

Attestanten godkjenner og iverksetter i samme steg. Backend kontrollsimulerer hele perioden og sammenligner
posteringene per måned med saksbehandlers simulering og kontrollerer erstatningsbeløpene mot
beregningen. Ved avvik, manglende måned eller endret grunnlag sender vi ingenting.

For produksjon legger vi til grunn at Infotrygd er lagt ned før vi behandler disse revurderingene.
Det importerte Infotrygd-grunnlaget endres derfor ikke i Infotrygd mens vi behandler dem.
Kontrollen av gjeldende vedtaksgrunnlag trengs fortsatt: Et nyere iverksatt vedtak i SU-appen
kan ha overtatt en eller flere av månedene vi revurderer.

Én servicemetode lagrer iverksatt behandling, vedtak og betalingsinformasjon i samme
databasetransaksjon. Den sender den kontrollsimulerte meldingen sist. Ved fortsatt ytelse inngår
erstatningslinjene i ordinær betalingshistorikk. Ved rent opphør lagres meldingen som en hendelse
knyttet til vedtaket, uten ordinære utbetalingslinjer. Kvitteringen lagres som en kvitteringshendelse
på saken med samme `utbetalingId`. Ingen nye tabeller eller kolonner trengs.
Vedtaksgrunnlaget endres ved iverksettelse. Godkjent kvittering ferdigstiller vedtaket og utløser
eventuelt vedtaksbrev. Den oppretter ikke et nytt vedtak.

`HISTORISK_IVERKSETTELSE_AKTIV` er på i Q1. Vanlig utviklingsmiljø og produksjon kan ikke sende
historiske oppdrag med dagens konfigurasjon. Backend avviser opprettelse hvis minst én valgt måned på
samme sak allerede har et iverksatt historisk revurderingsvedtak. Infotrygd-vedtaket kan fortsatt vises
som historikk. Vi støtter ennå ikke en ny revurdering av vedtaket fra SU-appen. Blandet ytelse og opphør
avvises ved beregning.

Spesifikasjonen bygger videre på kildevalideringen i branchen
`bau/valider-kildetype-historisk-revurdering`. Den endrer ikke reglene for ordinær revurdering.
Import, beregning og behandlingsflyt er beskrevet i
[historisk-import-og-revurdering.md](historisk-import-og-revurdering.md).

## Målet

Vi skal kunne revurdere valgte historiske måneder, også når personen ikke har tidligere SU-utbetalinger
eller løpende ytelse. Månedene utenfor valgt periode skal ha samme økonomiske resultat som før.

Ved første revurdering håndterer vi utbetalingen fra Infotrygd. Etter iverksettelse bygger senere
revurderinger av de samme månedene på vedtaket fra vårt system. Behandlingen er fortsatt historisk, men
betalingsflyten ligner ordinær revurdering: Vi korrigerer vårt eget oppdrag uten å sende nytt
Infotrygd-opphør.

```text
Vedtak fra Infotrygd for valgte måneder
                  |
                  v
Første historiske revurdering
  Teknisk opphør mot Infotrygd
  + eventuelle NY-erstatningslinjer fra vårt system
                  |
             iverksettelse
                  |
                  v
Historisk vedtak fra vårt system
                  |
                  v
Senere historisk revurdering
  Korriger resultatet i vårt system
  Ikke send nytt opphør mot Infotrygd
```

Overgangen gjelder bare månedene som er revurdert. Andre måneder på samme sak kan fortsatt ha Infotrygd
som gjeldende kilde. Hvis vi for eksempel har revurdert januar, kan februar fortsatt bygge på
Infotrygd-vedtaket. En revurdering av februar går da i den historiske kanalen som første revurdering
av den måneden. Det er ikke en ordinær revurdering. Dagens iverksettelse støtter ikke å sende en
ny historisk melding når appen allerede har sendt en melding på samme oppdrag.

## Avklarte krav

- Én revurdering skal ha én gjeldende kildetype i hele valgt periode: Infotrygd eller tidligere historiske
  revurderingsvedtak fra SU-appen. En blanding skal avvises med en eksplisitt domenefeil. Ulike vedtak-ID-er
  innenfor samme kildetype er tillatt.
- Den tekniske instruksen mot Infotrygd er bare tillatt når gjeldende kilde er Infotrygd.
  Behandlingskanalen eller bevarte Infotrygd-referanser er ikke tilstrekkelig.
- En senere revurdering av vårt historiske vedtak skal fortsatt bruke den historiske behandlingskanalen.
  Den skal ikke flyttes til ordinær revurdering. Hvis revurderingen gir en betalingsendring, sender vi
  en endring av vårt eget oppdrag uten nytt Infotrygd-opphør. Det gjelder også når vårt forrige vedtak
  var rent opphør og ny beregning gir positiv stønad. Da trenger meldingen nye ytelseslinjer dersom
  det ikke finnes tidligere ytelseslinjer fra oss å endre. Oppdragets endringskode og endringskoden
  på hver linje er to ulike felt. Q1-forsøket med en ny ordinær søknad etter rent opphør er
  beskrevet nedenfor. Det bekrefter ikke iverksettelse eller senere historisk revurdering.
- Beregning og simulering bytter ikke gjeldende kilde. Kilden byttes når et iverksatt historisk vedtak
  legges over tidslinjen.
- Før videre behandling av utbetalingen må vi sammenligne gjeldende vedtaksreferanse for hver måned
  med referansen vi låste da revurderingen ble opprettet. Før iverksettelse gjentar vi kontrollen.
- Første korrigering skal kunne sendes som ett samlet oppdrag med teknisk opphør og eventuell erstatningsytelse.
  Erstatningslinjer med nye linje-ID-er skal ha `kodeEndringLinje = NY`. Oppdragets `kodeEndring`
  er et separat felt og kan være `ENDR` selv om de nye linjene har `NY`.
  Den nye ytelsen skal inneholde fullt korrekt månedsbeløp, ikke en løs differansebetaling.
- Ved faktisk opphør av ytelsen skal det ikke sendes erstatningsytelse for månedene som opphører.
- Den valgte perioden består av hele kalendermåneder. Flere sammenhengende måneder kan bare grupperes
  dersom meldingsformatet og øvrige linjefelt tillater det.
- Vi skal ikke automatisk sende alle senere Infotrygd-måneder på nytt. Behov for andre tekniske linjer må
  begrunnes med faktisk meldingskontrakt og observerte resultater.

Teknisk opphør av gammel utbetaling og ny ytelse i samme oppdrag er ikke det samme som å blande faglig
ytelse og opphør i én beregning. Dagens begrensninger mot blandet faglig resultat og mot samtidig
etterbetaling og feilutbetaling beholdes.
Vanlig korrigering av en SU-utbetaling kan fortsatt bruke opphørslinjer når resultatet krever det.
Det som ikke skal gjentas, er det innledende særskilte opphøret mot Infotrygd.

### Korreksjon etter Q1-utprøving og sammenligning med BA

Det tidligere forsøksformatet brukte `ENDR` på erstatningslinjer med nye ID-er. Et Q1-forsøk ble
avvist med «DELYTELSE-ID/LINJE-ID ved endring finnes ikke». Nye erstatningslinjer er derfor endret
til `NY`, etter verifisering av samme skille i BA og ordinær SU-mapping.

I [familie-oppdrags simuleringsmapper](https://github.com/navikt/familie-oppdrag/blob/94c163d5ea1659facec1bba27ab66ecc7e3b26bb/src/main/kotlin/no/nav/familie/oppdrag/simulering/SimulerBeregningRequestMapper.kt)
styres linjens `NY`/`ENDR` av `erEndringPåEksisterendePeriode`, uavhengig av oppdragets endringskode.
[BA-testen for endret migreringsdato](https://github.com/navikt/familie-ba-sak/blob/fff4fe2c642d9ea1fc4edd329f752864c4fed80b/src/test/resources/cucumber/oppdrag/endretMigreringsdato.feature)
gjenbruker en eksisterende periode-ID for opphøret og lager en ny periode-ID for erstatningen.
Kolonnen «Kode endring» i denne testen gjelder oppdraget, ikke den enkelte linjen.

Opphørsformatet i SU-kandidaten er ikke endret av denne korreksjonen.
[Generatorversjonen BA bruker](https://github.com/navikt/familie-utbetalingsgenerator/blob/49defa2ff9d7ec324d7ce5e459a84873db5bc3b3/src/main/kotlin/no/nav/familie/felles/utbetalingsgenerator/Utbetalingsgenerator.kt)
opphører ikke en kjede uten en eksisterende siste andel. Det verifiserte BA-eksempelet bekrefter derfor ikke
førstegangsoppdrag med nye opphørs-ID-er i SU. Opphør, referanser og virkning utenfor revurderingsperioden
må fortsatt prøves i Q1 før hele meldingsformatet kan regnes som avklart.

## Arbeidsforutsetninger om Oppdrag

Følgende legges til grunn for arbeidet. De skal ikke behandles som hindringer som må avklares på nytt før
vi kan lage en meldingskandidat:

- Oppsettet mellom gammelt Infotrygd-fagområde for supplerende stønad og `SUALDER` finnes.
- Oppdrag identifiserer gamle oppdrag gjennom person og konfigurert fagområde. Vi trenger ikke gamle
  Infotrygd-linjereferanser for denne mekanismen.
- Første oppdrag på `SUALDER` kan inneholde bare `OPPH`, som er Oppdrags statuskode for opphør.
  Opphørslinjene får nye linje-ID-er, uten erstatningslinjer ved rent opphør.
- SU-appens saksnummer brukes som `fagsystemId`, identifikatoren for vårt oppdrag.
- Kravgrunnlag etter korrigeringen skal kunne behandles i vårt system.

Dette fastsetter ikke de konkrete XML-feltene eller hvordan Oppdrag avgrenser virkningen av et opphør.
Disse delene må prøves. Barnetrygdens gamle fagområde `IT05` skal ikke brukes som fagområde for SU.

## Hva som finnes i dagens kode

| Del | Verifisert oppførsel |
| --- | --- |
| `GjeldendeHistoriskInfotrygdVedtaksdata` | Bygger gjeldende resultat fra originalprojeksjonen og senere iverksatte månedsresultater. |
| `HistoriskInfotrygdMånedskilde` | Skiller `OriginalProjeksjon` fra `Revurderingsvedtak`. |
| `HistoriskInfotrygdRevurdering` | Låser vedtaksreferanser per måned og validerer én kildetype ved opprettelse og ny kontroll av gjeldende vedtak. |
| `UtbetalingRequestMapper` | Mapper vanlig `Ny` uten opphørsstatus. Vanlig `Endring` sendes som endring av en eksisterende linje. |
| `Utbetaling` | Krever en ikke-tom liste med ordinære utbetalingslinjer. |
| `SimuleringBodyXmlBuilder` | Har en intern variant som tar `OppdragRequest` og eksplisitt simuleringsperiode. |
| `SimuleringResponseMapper` | Filtrerer månedsresultater på vårt saksnummer og kjente fagområder, og avviser flere beholdte utbetalinger i samme måned. |
| `SimuleringProxyClientGcp` | Implementerer en egen historisk klientkontrakt med ufiltrert, typet respons og rå XML. I Q1 kan ordinær søknadssimulering bruke en kvittert historisk opphørslinje som forgjenger når saken mangler ordinære utbetalinger. |
| `HistoriskInfotrygdRevurderingPostgresRepo.lagreVedtak` | Bruker samme transaksjonskontekst som behandlingen og utbetalingen. |
| `FerdigstillVedtakService` | Slår opp historisk vedtak ved godkjent kvittering hvis det ikke finnes et ordinært vedtak. |
| Historisk `/iverksett`-route | Tilgjengelig i Q1. Returnerer konflikt når iverksettelse ikke er aktiv i miljøet. |

Vanlig `Endring.Opphør` forutsetter en eksisterende SU-linje i vår betalingshistorikk. Vi skal ikke lage
en kunstig tidligere SU-utbetaling eller svekke kjedeinvariantene for å representere et opphør mot Infotrygd.
At dagens modell ikke kan uttrykke dette direkte, er ikke bevis på en begrensning hos Oppdrag.

## Grunnlaget fra del 1

Første del inneholder en ren meldingsbygger med XML-tester. Byggeren skal ikke lagre eller iverksette noe,
gjøre nettverkskall eller åpne en ny route.

Del 1 inneholder også transport i den eksisterende simuleringsklienten, uten kobling til behandlingsflyten.
Del 2 kobler disse delene til service, lagring og route, som beskrevet nedenfor.

### Domenets utbetalingsgrunnlag

Kodeutkastet ligger i `domain/.../historisk/revurdering/utbetaling/HistoriskInfotrygdOppdragsgrunnlag.kt`.

Grunnlaget bygges fra revurderingen, dens beregning og ferske gjeldende vedtaksdata fra samme låste
projeksjon. Domenet skal kontrollere at behandlingen kan brukes, at beregningen dekker valgt periode,
at vedtaksreferansene ikke er endret, og at gjeldende kilde er Infotrygd.

Resultatet skal skille mellom teknisk opphør mot Infotrygd og eventuelle nye ytelsesbeløp. Et teknisk
opphør skal ikke gjøres om til en ordinær SU-endringslinje.

Kodeutkastet avviser fortsatt historiske måneder der gjeldende vedtak kommer fra vårt system.
Dette er en leveranseavgrensning for senere korrigering, ikke et forbud mot SU-utbetaling i en annen
periode. Sperren mot enhver eksisterende SU-utbetaling fra del 1 er fjernet i del 2.
Kildevalideringen gjenbrukes, ikke kopieres til meldingsbyggeren.

### Meldingsbygger i klientmodulen

Kodeutkastet ligger i
`client/.../oppdrag/simulering/historisk/HistoriskInfotrygdOppdragRequestBuilder.kt`.
Byggeren er intern i klientmodulen og returnerer et `UtbetalingRequest.OppdragRequest` for simulering.
Klientmodulen har allerede en avhengighet til domenemodulen.

Innverdiene omfatter utbetalingsgrunnlaget, saksnummer, personident, utbetalings-ID, behandler,
avstemmingsdata og nødvendige eksplisitte valg for det uverifiserte opphørsformatet.
Utbetalings-ID-en skal brukes som felles `henvisning` i meldingen.

Ukjente felt skal ikke få standardverdier som ser verifiserte ut. En kandidat skal merkes som
utforskende. Manglende nødvendige valg skal gi typed feil, ikke en delvis eller tilsynelatende gyldig melding.
Oppdragets endringskode og opphørslinjenes endringskode, datoer og sats er eksplisitte innverdier uten
standardverdier. Erstatningslinjenes kode er derimot fast `NY`. Linje-ID-er og eventuelle referanser til
foregående linjer i samme meldingskandidat må velges eksplisitt. Utkastet lager én opphørslinje per valgt måned.
Opphørslinjens statusdato følger valgt måned; oppgitte vedtaksdatoer er uverifiserte formatvalg og beviser
ikke hvilken periode Oppdrag påvirker.

Eksisterende `buildXmlRequestBody(simuleringsperiode, request)` kan brukes uten å endre vanlig
utbetalingsmapping. Ingen nye modulavhengigheter, utvidelse av `internal`-synlighet eller endringer i ordinær
`trengerNyttOppdrag()` er planlagt i første leveranse.
Den eksisterende XML-byggeren for simulering skriver linjens saksbehandler-ID `SU` som attestant-ID.
Del 2 beholder dette som i ordinær simulering. Det betyr ikke at behandlingen er attestert;
håndteringen ved faktisk iverksettelse må avklares separat.

### Tilfeller byggeren må skille mellom

Alle radene nedenfor forutsetter at gjeldende kilde er Infotrygd.

| Gjeldende resultat | Nytt resultat | Foreslått håndtering |
| --- | --- | --- |
| Ytelse | Ytelse med endret beløp | Teknisk opphør av gammel utbetaling og fullt korrekt ny ytelse i samme oppdrag. Eksakt format må prøves. |
| Ytelse | Opphør | Teknisk opphør uten ny ytelse. Eksakt format må prøves. |
| Ytelse | Ytelse med uendret beløp | Vedtak uten beløpsendring er tillatt. Om det trengs et betalingsoppdrag og teknisk opphør, er ikke bestemt. |
| Ingen ytelse | Ytelse | Ny ytelse er nødvendig. Behovet for teknisk opphør må avklares. |
| Ingen ytelse | Opphør | Behovet for et betalingsoppdrag må avklares. |

Infotrygd som kilde er et tillatelsesvilkår, ikke en regel om at alle måneder automatisk skal ha
opphørsinstruks. Åpne tilfeller skal ikke få en ny fagregel gjennom en teknisk standardverdi.

## Perioder og faktisk simulering

Eksempel: Saksbehandler revurderer mars til mai 2018. Personen har ingen løpende ytelse.
Meldingskandidaten skal beskrive korrigeringen for mars til mai, med teknisk opphør og eventuelle nye
fulle månedsbeløp. Den skal ikke automatisk ta med juni og senere Infotrygd-måneder.

Før produksjonsretning velges, må vi se hvilken periode Oppdrag faktisk påvirker. At XML-en bare nevner
valgte måneder, beviser ikke at virkningen er avgrenset til dem. Vi skal heller ikke anta at resten av
den gamle kjeden opphører.

Historisk simulering bruker revurderingsperioden som simuleringsperiode.
Vi må undersøke hele responsen, også opplysninger fra gammelt fagområde eller annet `fagsystemId`.
Ordinære filtre skal ikke fjernes globalt.

### Transporten fra del 1

`SimuleringProxyClientGcp.simulerHistoriskUtbetaling(request, simuleringsperiode)` tar
meldingskandidaten og en eksplisitt simuleringsperiode. Kalleren bruker det validerte
`HistoriskInfotrygdOppdragsgrunnlag` og meldingsbyggeren før dette kallet.
Metoden er intern i klientmodulen. Del 2 bruker den gjennom `HistoriskSimuleringClient` i domenemodulen,
implementert av samme `SimuleringProxyClientGcp`. Det er ikke lagt til modulavhengigheter eller utvidet
`internal`-synlighet. Det ordinære `SimuleringClient`-grensesnittet er uendret.

Historisk og ordinær simulering deler HTTP-kallet til `/simulerberegning`, autentisering med
OBO- eller systemtoken og mapping av proxyfeil. Ordinær simulering bruker fortsatt
`SimuleringResponseMapper` med sine eksisterende filtre.

Den interne transportmetoden returnerer `HistoriskSimuleringTransportrespons` med hele den eksisterende
`SimulerBeregningResponse`-modellen og rå XML. Perioder, fagområder, oppdragsreferanser og detaljer
filtreres ikke bort, heller ikke ved ukjente klassekoder eller flere oppdrag i samme periode.
Infomeldinger og fravær av beregning beholdes som i proxyens respons. Et svar uten beregning
gjøres ikke om til en nullutbetaling. Ugyldig XML gir teknisk feil, også ved HTTP 200.
Del 2 mapper responsen til en egen historisk modell. Ordinær `Simulering` brukes ikke:
den har bare én utbetaling per måned, og den ordinære mapperen filtrerer på saksnummer, fagområde og
kjente klassekoder. Råsvaret alene gjør ikke den filtrerte modellen egnet for historisk resultatvisning.
Tolkning av økonomisk resultat på tvers av fagområder gjenstår.

Ingen kall mot et eksternt miljø er gjort som del av kodeutkastet. Tilkobling og miljøvalg er
forutsetninger for senere utprøving, ikke nye klienter eller miljøendringer i dette utkastet.
Reelle persondata og rå meldinger fra miljøene skal ikke legges i ordinær logg, dokumentasjon eller
testfasiter. Rå forespørsel og respons ved feil i XML-tolkningen går bare til sikkerlogg.
Testene bruker syntetiske data.

Simulering alene bekrefter ikke at faktisk iverksettelse, kvittering, kravgrunnlag og senere
revurderinger virker. Dette må prøves i egnet testmiljø før produksjonsiverksettelse åpnes.

## Del 2: Behandlingsflyt og kontrakt til frontend

Kompatibilitet: ikke nødvendig for det tidligere simuleringsfeltet fra del 1.
Produksjon: simuleringsflyten er ikke lansert. Konsumenter/data: ingen for dette feltet, avklart i oppgaven.
Eksisterende behandlinger, beregninger og importdata beholdes. Den eksisterende JSON-kolonnen brukes;
ingen tidligere Flyway-migrering er endret.

`HistoriskInfotrygdRevurderingService` kontrollerer behandlingsstatus, beregning og gjeldende vedtak
før klientkallet. Oppdragsgrunnlaget bygges og valideres bare én gang. Kallet gjøres uten å holde
en database-session åpen. Simuleringen bruker behandlingen og grunnlaget som ble hentet før kallet.
Behandlingen, vedtaksgrunnlaget og SU-utbetalingshistorikken gjenleses eller sammenlignes ikke etter
klientkallet. Responsen må fortsatt inneholde et gyldig beregningsresultat for riktig person før
simuleringen lagres.

Resultatet lagres sammen med en kopi av beregningen. Ny beregning fjerner tidligere simulering,
også ved identiske beløp. `SIMULERT` krever et vellykket klientkall, beregningsresultat for riktig person
og minst én returnert beregningsperiode. En infomelding uten beregning regnes ikke som nullutbetaling
eller vellykket simulering. Disse kontrollene bekrefter teknisk gyldighet, ikke at meldingskandidaten
har riktig økonomisk virkning.

Meldingskandidaten bruker saksnummeret som `fagsystemId`. Oppdragets endringskode er `NY` uten tidligere
SU-utbetaling og `ENDR` med tidligere SU-utbetaling. Opphørslinjene har `NY`, nullsats og den enkelte
revurderingsmåneden som vedtaksperiode og statusdato. Eventuelle erstatningslinjer har `NY`, fullt
nytt månedsbeløp og ingen referanse til tidligere linjer. Dette er eksplisitte valg for utprøving.
De beviser ikke at kobling til eksisterende linjer er unødvendig eller at senere utbetalinger er upåvirket.
Det bygges ikke nye linjer for senere måneder.

### Endepunkt og svar

`POST /historisk/alderssak/revurderinger/{revurderingId}/simuler` krever saksbehandlerrolle og
samme persontilgang som øvrige historiske ruter, inkludert eksisterende avgrensning for Q1-testmodus.
Vellykket lagring auditeres som endring. Avvist persontilgang og klient-/domenefeil følger eksisterende
auditmønster.

Endepunktet kalles uten request-body. Backend henter revurderingen og bruker hele
revurderingsperioden som simuleringsperiode.

Vellykket kall returnerer `200` med oppdatert `HistoriskInfotrygdRevurderingResponse`.
Feltet `simulering` er `null` før simulering og etter ny beregning. Når resultatet finnes, inneholder det:

| Felt | Innhold |
| --- | --- |
| `simuleringsperiode` | Revurderingsperioden som backend ba Oppdrag simulere. |
| `simulert` | Tidspunktet resultatet ble mottatt og knyttet til beregningen. |
| `harEksisterendeSuOppdrag` | Om saken hadde oversendte SU-utbetalinger ved simuleringen. |
| `resultat` | Person, beregningsdato, faggruppe, Oppdrags samlede beløp og alle beregningsperioder. |
| `resultat.perioder[].utbetalinger[]` | Alle fagområder og `fagsystemId`, oppdragsreferanser, mottaker, forfall, feilkonto og detaljer. |
| `infomelding` | Eventuell infomelding, også når beregningen finnes. |
| `beregnedeMånedsbeløp` | Én rad per måned (`YYYY-MM`), med `gammeltBeløp`, `nyttBeløp` og `differanse` (nytt minus gammelt). Ved opphør er `nyttBeløp` 0. |

Den lagrede beregningen inneholder den nye ytelsen, men ikke det tidligere vedtaksbeløpet.
Vi lagrer derfor det tidligere beløpet per måned sammen med simuleringen, slik at vi kan
vise hva ytelsen ble endret fra, og hvor stor den beregnede differansen er. En reduksjon
og et opphør kan gi samme posteringer fra Oppdrag selv om differansen er ulik. Når
behandlingen åpnes på nytt, viser vi de samme tallene uten å hente månedsgrunnlaget på nytt.

`gammeltBeløp` er vedtaksbeløpet fra grunnlaget som ble brukt ved simulering, ikke dokumentasjon
på hva som ble utbetalt. `nyttBeløp` kommer fra beregningen som ble simulert. Differansen sier
ikke noe om endringer i en tidligere uoppgjort feilutbetaling.

Detaljer beholder beløp, perioder, tilbakeføring, klassekode, klassetype og øvrige returnerte referanser.
Ukjente koder filtreres ikke bort. `resultat.beløp` skal ikke vises som beregnet SU-etterbetaling:
Oppdrags beløp kan omfatte andre ytelser. Rå XML lagres, men inngår ikke i frontend-responsen.
Vanlig henting av behandlingen returnerer samme lagrede resultat uten nytt klientkall.

Kompatibilitet: Det nye feltet er obligatorisk. Historisk simulering er bare i test, og ingen
simuleringer i gammelt format må bevares. Eventuelle gamle simuleringer må erstattes i testmiljøet.

JSON-formen er låst i `HistoriskSimuleringJsonTest`.

| HTTP-status | Feilkode |
| --- | --- |
| `401` / `403` | Eksisterende autentiserings- og tilgangsfeil. |
| `404` | Eksisterende feil for ukjent historisk behandling. |
| `409` | `historisk_simulering_ugyldig_vedtaksgrunnlag` eller `historisk_simulering_ugyldig_tilstand`. |
| `502` | `historisk_simulering_klientfeil` eller `historisk_simulering_ugyldig_resultat`. |

Frontend støtter simuleringskallet, `SIMULERT`, resultatvisning og sperregrunnen
`MANGLER_SIMULERING`. Feil fra simuleringsendepunktet skal vises ved simuleringshandlingen.
Backend håndhever kravet om gyldig simulering før sending til attestering.

### Aktivering og avgrensning

Utprøving mot Oppdrag skjer i Q1. Simuleringsendepunktet har ikke et eget aktiveringsflagg.
Lokalt bruker vi en stub for simulering og kontrollsimulering av fortsatt ytelse og rent
opphør. Betalingsstubben sender ikke meldinger til Oppdrag. Den lokale kvitteringsjobben
lager godkjente kvitteringer slik at vedtak kan ferdigstilles. Test bruker stub eller
injisert fake, aldri en ekte historisk simuleringsklient.

Gyldig lagret simulering av siste beregning kreves alltid før sending til attestering.
Når simuleringen mangler eller ikke gjelder siste beregning, avviser backend sendingen
og oppgir `MANGLER_SIMULERING` i responsens sperregrunner. Kravet styres ikke av et
`HISTORISK_SIMULERING_KREVES_FOR_ATTESTERING`-flagg. Backend kontrollerer også at vedtakene
som revurderes ikke har endret seg før sending til attestering.

Iverksettelsesruten returnerer `409` med `historisk_infotrygd_utbetalingsdesign_ikke_avklart`
i miljøer der iverksettelse ikke er aktiv. Simulering og attestering sender ikke betalingsoppdrag.

### Utprøving i Q1

Deler av utprøvingen er gjennomført. Registrer avidentifiserte observasjoner, valgt periode,
meldingskandidat og resultat for hvert tilfelle. Ikke legg persondata eller rå meldinger i dokumentasjonen.

| Tilfelle | Det som skal dokumenteres | Status |
| --- | --- | --- |
| Bare tidligere Infotrygd-utbetaling, ingen løpende ytelse | Gammel og ny utbetaling i valgt periode; hvilke fagområder og oppdragsreferanser som returneres. | Historisk etterbetaling og senere ordinær utbetaling fikk begge `OK`. Posteringene var ikke synlige ved kontrollen. |
| Infotrygd i 2018 og SU-utbetaling i en senere periode | Om valgt kandidat fungerer på samme `fagsystemId`, og om teknisk kobling til eksisterende linjer trengs. | Ikke prøvd |
| Rent opphør | Resultatet uten erstatningsytelse og hvordan tidligere utbetaling vises. | Godkjent kvittering for opphøret. Ny ordinær søknad er simulert, men ikke iverksatt. |
| Flere fagområder og oppdragsreferanser | Hva som kan summeres som SU-resultat, og hva som tilhører andre ytelser. | Ikke prøvd |

At en person har senere løpende ytelse, er ikke en faglig avvisningsgrunn for en tidligere historisk
periode. Virkningen på måneder utenfor valgt periode, kravgrunnlag og senere korrigering av
SU-utbetaling må fortsatt avklares.

#### Kravgrunnlag etter postering

En feilutbetaling i simuleringen eller en godkjent kvittering bekrefter ikke at vi har mottatt
et kravgrunnlag. Følg opp de historiske iverksettelsene i Q1 når posteringene er synlige:

- **Rent opphør:** Hvis stønad allerede var utbetalt for månedene som opphører, sjekk om
  feilutbetalingen gir et kravgrunnlag for de berørte månedene.
- **Reduksjon med fortsatt ytelse:** Prøv en måned der tidligere utbetaling er høyere enn ny
  stønad. Sjekk om kravgrunnlaget gjelder differansen, ikke hele den tidligere utbetalingen.
- **Etterbetaling:** Sjekk at korrigeringen og den senere ordinære utbetalingen ikke gir et
  kravgrunnlag dersom ingen måned får redusert stønad.

Kontroller at eventuelt kravgrunnlag er knyttet til riktig sak og at måneder utenfor endringen
ikke inngår. Dette er testpunkter, ikke bekreftede resultater.

#### Ordinær søknad etter historisk iverksettelse

Ved rent historisk opphør lagrer vi ingen rad i `utbetaling`. Saken har dermed ingen ordinær
utbetalingslinje å bruke som forgjenger, selv om Oppdrag har registrert oppdraget. Uten en
forgjenger bygger den ordinære simuleringen et nytt oppdrag (`NY`).

I Q1 kaller `SøknadsbehandlingServiceImpl` derfor
`historiskOpphørForSimulering?.hentSisteOpphørslinjeMedOkKvittering(sak.id)` når saken ikke har
ordinære utbetalinger. Oppslaget starter med de iverksatte historiske vedtakene og bruker
beregningen til å finne rene opphør. For et rent opphør sjekker det siste kvittering for
vedtakets `utbetaling_id`. Bare ved `OK` eller `OK_MED_VARSEL` leser det opphørsmeldingen og
henter siste `delytelseId` fra XML-en som ble sendt. Den ordinære simuleringen bruker da `ENDR`
på oppdraget og setter `refDelytelseId` på den første nye linja.
Dette endrer ikke lagret linjehistorikk eller ordinær iverksettelse. Ved historisk etterbetaling
finnes erstatningslinjene allerede i den ordinære utbetalingshistorikken.

Uten kvittering eller ved `FEIL` stopper appen både ordinær simulering og kontrollsimulering før
iverksettelse. Den gjenbruker de samme kvitteringsfeilene som for ordinære utbetalinger.

Q1-utprøving 23. desember 2026:

| Historisk iverksettelse | Resultat for ordinær søknad |
| --- | --- |
| **Rent opphør:** Oppdrag kvitterte `OK`. Meldingen inneholdt bare opphørslinjer, og saken hadde ingen ordinær utbetalingslinje. | Oppdrag godtok ordinær simulering for januar–februar 2027 med siste kvitterte opphørslinje som forgjenger. Oppdraget hadde `ENDR`, den nye ytelseslinja hadde `NY`, og `refDelytelseId` pekte på opphørslinja. Tilpasningen brukes bare ved simulering. Ordinær iverksettelse etter rent opphør er ikke prøvd. |
| **Etterbetaling på avsluttet Infotrygd-stønad:** Oppdrag kvitterte `OK` for juli 2025. Den importerte stønaden opphørte 31. august 2025, selv om vedtaksperioden var registrert til 31. mars 2026. | Ordinær simulering for juni–juli 2026 viste 0 kr tidligere utbetalt i perioden. Den ordinære utbetalingsmeldingen fikk deretter `OK`. En ordinær søknad for mars 2026 lot seg også simulere. Mars ligger etter stønadens opphørsdato, så forsøket tester ikke en sperre mot faktisk overlapp. |
| **To andre etterbetalinger:** Oppdrag kvitterte `OK` for korrigeringer i henholdsvis februar 2025 og januar–februar 2025. Bare erstatningslinjene inngikk i ordinær betalingshistorikk. | Ordinær simulering ble avvist med `BB15003F` på begge sakene, selv om diagnostikken viste `ENDR` på oppdraget, `NY` på den nye linja og forventet referanse til siste erstatningslinje. |

#### Lagring av melding og kvittering

Tabellene ligger i samme PostgreSQL-database (`supstonad`) i hvert miljø. Nais-manifestene
konfigurerer separate instanser: `supstonad-db-15-dev-q1` i Q1, `supstonad-db-15-dev` i vanlig
dev og `supstonad-db-15-prod` i produksjon. Dette er SU-appens databaser, ikke Oppdrags database.

| Data | Lagring i SU-appen |
| --- | --- |
| Historisk vedtak | `historisk_infotrygd_revurderingsvedtak` lagrer blant annet beregningen og `utbetaling_id`. Den inneholder ikke den utgående XML-en. |
| Sendt XML ved rent opphør | `hendelse.data ->> 'melding'` for `HISTORISK_INFOTRYGD_OPPHØRSMELDING`. `hendelse.entitetId` peker på det historiske vedtakets ID. |
| Mottatt kvittering | `hendelse.data ->> 'originalKvittering'` for `MOTTATT_UTBETALINGSKVITTERING`. Ved kobling til saken lagres `KNYTTET_UTBETALINGSKVITTERING_TIL_SAK` med referanse til råhendelsen, `utbetalingId`, `utbetalingsstatus` og den originale kvitteringen. Sak og versjon ligger på hendelsesraden. |
| Sendt XML ved etterbetaling | `utbetaling.utbetalingsrequest ->> 'value'`. Erstatningslinjene lagres i `utbetalingslinje`, og kvitteringen lagres også i `utbetaling.kvittering`. |

Utbetalings-ID-en har typen `UUID30` og ligger normalt i `utbetaling.id`. Rent opphør har ingen
rad i `utbetaling`. Den samme ID-en lagres derfor i `historisk_infotrygd_revurderingsvedtak.utbetaling_id`
og som `data.utbetalingId` på både opphørsmeldingen og sakskvitteringen. Den knytter kvitteringen
til den sendte meldingen og er ikke det samme som hendelsens egen ID eller vedtakets ID.

Når kvitteringsmottaket ikke finner en ordinær utbetaling, sjekker det at saken har en historisk
opphørsmelding med samme utbetalings-ID. For et slikt opphør lagrer mottaket bare sakskvitteringen.
Ved ordinær utbetaling, også etter historisk etterbetaling, oppdaterer det i tillegg
`utbetaling.kvittering`.

Oppslaget leser allerede kvitteringsstatusen som et eget felt på sakshendelsen. Det tolker ikke
råkvitteringen. Det eneste oppslaget henter fra XML, er siste linje-ID i **den utgående
opphørsmeldingen**. Hvis vi vil fjerne XPath-oppslaget senere, kan vi lagre den ID-en som et eget
felt på opphørshendelsen når vi skriver meldingen, uten å endre hvordan vi lagrer råkvitteringen.

#### Feilkoder observert i Oppdrag

| Feilkode | Hva som skjedde i Q1 |
| --- | --- |
| `B110008F` («Oppdraget finnes fra før») | Etter rent historisk opphør avviste Oppdrag ordinær simulering med `NY` på oppdraget. Simuleringen lyktes da forespørselen brukte `ENDR` og refererte til den kvitterte opphørslinja. |
| `BB15003F` («For mange overlappende oppdrag på fagområdet») | Oppdrag avviste ordinær simulering etter to historiske etterbetalinger. De sendte historiske linjene hadde sluttdato i 2025, før de nye simuleringsperiodene i 2026 og 2027. Infotrygd-importen hadde åpen stønad og en senere beløpsrad uten sluttdato på begge sakene. Feilsvaret sier ikke hvilke oppdrag eller perioder Oppdrag sammenlignet. Det er ikke avklart om de åpne periodene eller meldingsformatet bidro til avvisningen. |

Bruk Oppdragets svar til å bekrefte om Oppdrag godtok simuleringen eller utbetalingsmeldingen.
`OK` på en utbetalingsmelding bekrefter ikke at den er postert eller utbetalt. Når posteringene
blir synlige, sjekk at den historiske korreksjonen gjelder juli 2025, at august 2025 er uendret,
og at den ordinære utbetalingen gjelder juni–juli 2026. Test ordinær iverksettelse etter rent opphør
separat før den flyten regnes som bekreftet. Ingen av forsøkene bekrefter en sperre mot å velge en
ordinær søknadsperiode som faktisk overlapper med Infotrygd-stønad.

## Videre produksjonsarbeid

Dette er nødvendige arbeidspunkter, ikke en godkjent detaljarkitektur:

1. **Representasjon og betalingshistorikk:** Finn en typet representasjon av Infotrygd-instruksen utenfor
   ordinær SU-linjekjede. Nye ytelseslinjer må bli ekte SU-linjer som senere revurderinger kan korrigere.
   Gjenbruk eksisterende lagring og transport der det er mulig. Ingen ny tabell er besluttet.
2. **Rent opphør:** Første leveranse lagrer melding og kvittering som hendelser. Før produksjon må vi
   ta med opphørsmeldingene i varsling om manglende kvittering og i grensesnittavstemmingen. Vedtak uten
   betalingsoppdrag er et eget tilfelle og dekkes ikke av rent opphør.
3. **Eksisterende SU-oppdrag:** Avklar kobling til vår betalingskjede og eventuell rekonstruksjon av senere
   SU-linjer. Dette er noe annet enn å sende senere Infotrygd-måneder på nytt. Uendrede måneders resultat skal bevares.
4. **Iverksettelse:** Én orkestrator skal kontrollere ferskt vedtaksgrunnlag, attestering og simulering, og
   lagre historisk vedtak, behandling og nødvendig betalingsinformasjon med samme transaksjonskontekst.
   `lagreVedtak` må kunne bruke denne konteksten uten å starte en nestet transaksjon.
5. **Publisering og feil:** Følg mønsteret for manuell iverksettelse med publisering sist i transaksjonen.
   Feil som skal rulle tilbake må utløse eksplisitt avbrudd. `Left` alene gir ikke rollback.
   Ny utsending må bruke samme identitet og lagrede melding, ikke lage et nytt oppdrag ved hvert forsøk.
6. **Kvittering og ferdigstilling:** Både koblingen til utbetalingen og ferdigstilling av historisk vedtak
   må støttes. Det er ikke tilstrekkelig at kvitteringen kan lagres på utbetalingen.
7. **Kravgrunnlag:** Verifiser returnerte identifikatorer og sørg for oppslag fra `utbetalingId` til
   historisk vedtak, sak og behandling. Senere revurderinger skal fortsatt gå i historisk kanal.
8. **Ny revurdering:** Implementer simulering og iverksettelse for endring av vårt eget oppdrag etter
   reglene over. Første leveranse støtter ikke denne flyten.

Løsningen må avklare hvordan instruksen og meldingen bevares for etterprøvbarhet, gjenlesing og retry.
At XML kan lagres, er ikke alene en beslutning om hvilken domenetilstand som skal lagres.
Endringer i modulansvar, modulavhengigheter eller eksisterende synlighet krever et eget valg før implementering.
Bakoverkompatibilitet og eventuelle datamigreringer må vurderes mot faktisk produksjonsstatus og lagrede data.

### Skisse for å endre vårt eget oppdrag

Dette er et forslag til videre arbeid. Dagens løsning sperrer opprettelse for måneder som et historisk
revurderingsvedtak fra SU-appen allerede har overtatt.

Ved første revurdering sender vi Oppdrag et teknisk opphør mot Infotrygd og eventuelle nye
erstatningslinjer med fullt, korrigert månedsbeløp. Når SU-appen har overtatt måneden, bygger vi en
senere korrigering fra **vår egen betalingshistorikk og våre egne linjereferanser**, ikke fra de
opprinnelige Infotrygd-referansene. Vi sender ikke det tekniske Infotrygd-opphøret på nytt.

1. Finn gjeldende historisk vedtak per måned, og beregn nytt resultat i den historiske behandlingen.
2. Hent kvittert betalingshistorikk for saken. Bygg en endring av eksisterende SU-oppdrag. En endring
   av en eksisterende SU-linje bruker referansen til den linjen. En ny linje får ny linje-ID og
   `kodeEndringLinje = NY`, selv om endringskoden på oppdraget er `ENDR`. Ta med senere SU-linjer
   bare når linjekjeden krever det, og behold beløp og virkning utenfor valgt periode.
3. Simuler endringen og kontrollsimuler før iverksettelse. Bruk de faktiske linjene til å avgrense
   simuleringsperioden hvis meldingen også viderefører senere linjer. Lagre det nye historiske vedtaket
   og betalingsinformasjonen i samme transaksjon, publiser sist og følg opp kvitteringen.

**Hva vi kan gjenbruke:** Behold historisk månedsberegning og historisk vedtak. Undersøk om
`Utbetalingshistorikk` kan bygge og videreføre linjekjeden fra de historiske månedsresultatene, og
gjenbruk ordinær meldingsmapping, transport og kvitteringsbehandling der kontrakten passer.
`Utbetalingsstrategi.NyAldersUtbetaling` viser hvordan ordinær ytelse bygger på eksisterende linjer,
men tar en ordinær `Beregning`. Vi skal ikke lage en kunstig ordinær beregning for å bruke strategien.

**Unntak etter rent opphør:** Oppdraget kan finnes hos Oppdrag selv om vi ikke har lagret ordinære
ytelseslinjer. Da kan vi ikke endre en ytelseslinje som ikke finnes. Hvis ny beregning gir ytelse, må vi
lage nye linjer på det eksisterende oppdraget og avklare forgjengerreferansen. Q1-forsøket med siste
kvitterte opphørslinje som forgjenger er et utgangspunkt, men bekrefter bare simulering av ordinær
søknad, ikke historisk iverksettelse.

## Det som fortsatt må bestemmes eller prøves

| Tema | Konkret spørsmål |
| --- | --- |
| Meldingsformat | Godtar Oppdrag kombinasjonen av nye erstatningslinjer med `NY`, oppdragets `NY`/`ENDR`, opphørslinjens endringskode, `OPPH`, datoer og sats? |
| Periodeeffekt | Hvordan avgrenses korrigeringen til valgte måneder, og trengs det tekniske linjer utenfor dem? |
| Eksisterende SU-oppdrag | Hvordan kobles historisk korrigering til eksisterende SU-linjer på samme saksnummer? |
| Ingen økonomisk endring | Når kreves betalingsoppdrag eller teknisk opphør ved uendret beløp eller allerede opphørt måned? |
| Rent opphør og ingen melding | Hvordan representeres historisk vedtak og betaling når det ikke finnes nye ytelseslinjer, eller ikke skal sendes noen melding? |
| Simuleringsresultat | Hvordan viser responsen gammel og ny utbetaling, og hva må til for korrekt nettoresultat og kryssjekk? |
| Kravgrunnlag | Hvilket fagområde, `fagsystemId` og `utbetalingId` kommer tilbake i de aktuelle tilfellene? |

## Tester og godkjenningskriterier

Kildevalideringen har egne tester på den underliggende branchen og skal ikke implementeres på nytt her.

Kodeutkastet inneholder disse testene:

- `HistoriskInfotrygdOppdragsgrunnlagTest` følger originalt Infotrygd-vedtak gjennom første revurdering og
  et iverksatt historisk SU-vedtak til neste revurdering. Bare første revurdering får Infotrygd-grunnlag.
  Det testes både med ytelse og rent opphør i første vedtak. Samme test bruker den faktiske
  overlagringen av iverksatte månedsresultater, ikke bare en manuelt byttet kildetype.
- Domenetestene avviser også endret vedtaksgrunnlag, uendret beløp, allerede opphørt gammel ytelse og
  beregning som ikke dekker hele valgt periode.
- `HistoriskInfotrygdOppdragRequestBuilderTest` låser XML-kandidater med teknisk `OPPH` og
  erstatningslinjer med `NY` og fullt nytt beløp. Den tester også rent opphør uten erstatningslinjer,
  felles henvisning, manglende formatvalg, kolliderende linje-ID-er og ukjente linjereferanser.
- `SimuleringProxyClientGcpTest` sender meldingskandidater gjennom klienten til lokal WireMock.
  De nye testene dekker OBO- og systemtoken, rent opphør, infomelding uten
  beregning, proxyfeil og ugyldig XML. De kontrollerer at flere oppdrag, andre fagområder og ukjente
  klassekoder beholdes, og at råsvaret ikke endres. Eksisterende tester dekker ordinær simulering.

Dette er domene-, XML- og klienttester uten database eller eksternt Oppdrag-kall. Klienttestene gjør
HTTP-kall bare til lokal WireMock. Testene håndhever utkastets kildegrense, meldingsform og transport,
men tester ikke en ferdig senere SU-korrigeringsflyt. Den flyten er ikke koblet inn ennå.

Meldingsbyggeren skal testes med fast XML-fasit for hver valgt formatkandidat. Testene skal dekke første
oppdrag uten tidligere SU-utbetaling, nye fulle beløp, rent opphør uten erstatningsytelse, felles
utbetalingsreferanse og eksplisitt avvisning av tilfeller første leveranse ikke støtter.
Kontrollen av kilde og uendrede vedtaksreferanser skal dekke at grunnlaget har endret seg etter beregning.

Ved senere integrasjon skal vi også teste eksisterende SU-oppdrag, etterfølgende revurdering uten nytt
Infotrygd-opphør, gjeninnvilgelse etter rent opphør, kvittering, ferdigstilling, kravgrunnlag og ny utsending.
Databaseendringer krever databaseintegrasjonstester.

XML-tester dokumenterer hva vi sender, ikke at Oppdrag godtar meldingen eller gir riktig periodeeffekt.
Utprøving i testmiljø må vise at valgt periodes resultat blir korrekt, at andre måneders resultat bevares,
og at hele oppfølgingen kan gjennomføres.

Del 2 har nye service-, database-, route- og kontraktstester. De dekker blant annet simulering og
attestering, rent opphør, endret grunnlag, klientfeil, ny beregning, gjenlesing og audit. Testene er
ikke kjørt. Minste kontroll av endringen er:

```sh
./gradlew :client:test --tests '*SimuleringProxyClientGcpTest' --tests '*HistoriskInfotrygdOppdragRequestBuilderTest'
./gradlew :domain:test --tests '*HistoriskInfotrygdRevurderingTest' :service:test --tests '*HistoriskInfotrygdRevurderingServiceTest' :database:test --tests '*HistoriskInfotrygdRevurderingPostgresRepoTest' :web:test --tests '*HistoriskSimulering*' :common:infrastructure:test --tests '*ApplicationConfigTest' :web-regresjonstest:compileKotlin
./gradlew :client:spotlessCheck :domain:spotlessCheck :service:spotlessCheck :database:spotlessCheck :web:spotlessCheck :test-common:spotlessCheck :common:infrastructure:spotlessCheck :web-regresjonstest:spotlessCheck
```
