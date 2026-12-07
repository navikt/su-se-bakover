# Oppgaver i Gosys

**Status:** `verified`. Kontrollert mot kode, eksisterende tester og
brukerobservasjoner fra Gosys og et fullstendig oppgavesvar 2026-12-04.
Underkjenning og retur er kontrollert mot kode, ikke observert i eksemplet.

**Omfang:** Ordinær søknadsbehandling, revurdering og klage. Personhendelser,
Klageinstanshendelser, regulering, tilbakekreving og historiske
Infotrygd-behandlinger er ikke omfattet.

## Oppgavens felter

Ved opprettelse inneholder oppgaven personidentifikator, saksreferanse, tema,
behandlingstema, behandlingstype, oppgavetype, prioritet, aktiv dato, frist,
beskrivelse og eventuell journalpost og tildeling.

| Felt | Ved opprettelse |
|---|---|
| Tema | Supplerende stønad (`SUP`) |
| Behandlingstema, vist som «Gjelder» | Alder eller uføre flyktninger, etter sakstype |
| Behandlingstype | Søknad, revurdering eller klage |
| Oppgavetype | Behandle sak (`BEH_SAK`) |
| Prioritet | Normal (`NORM`) |
| Aktiv dato og frist | Aktiv dato settes ved opprettelse; fristen er 30 dager senere |
| Opprinnelig beskrivelse | ` Saksnummer : <saksnummer>` |
| Journalpost | Søknadens eller klagens journalpost; ingen ved opprettelse av ordinær revurdering |

Gosys viser også registrert av, sist oppdatert av, beskrivelsehistorikk, tildeling
og tilknyttede dokumenter. **Registrert av og sist oppdatert av er ikke det samme
som tildelt saksbehandler.** At en ident vises under disse feltene, beviser ikke
at oppgaven er tildelt vedkommende. Søknadsoppgaven opprettes uten tildelt ressurs
i `SøknadServiceImpl.opprettOppgave`.

## Hovedflyt for søknad

**Oppgavestatus og oppgavetype er forskjellige felt.** «Behandle sak» og
«Attestering» er oppgavetyper, ikke statuser. I eksemplet er oppgavestatus
Åpen (`AAPEN`) gjennom hele behandlingen, til den blir Ferdigstilt
(`FERDIGSTILT`) ved lukking.

Boksene viser verdiene etter hvert steg. Pilene viser hva som endres og hvilken
kommentar som legges til. Identene `Z123456` (saksbehandler), `Z654321`
(attestant), saksnummer `10001234` og oppgave-ID `123456` er fiktive.

### Observert flyt fra søknad til ferdigstilt oppgave

Oppgaven opprettes med beskrivelsen ` Saksnummer : 10001234`, søknadens
journalpost og tildelt enhet 4815. Ingen kommentar sendes ved opprettelse.
Hendelsen vises som «Du opprettet oppgaven».

```text
+---------------------------------------+
| 1. Oppgave opprettet                   |
| Status:       AAPEN                   |
| Oppgavetype:  Behandle sak             |
| Medarbeider:  Ikke tildelt              |
+---------------------------------------+
    |
    | Start behandling
    | Hendelse: "Du tok til deg oppgaven"
    | ENDRET: Medarbeider Ikke tildelt -> Z123456
    | Kommentar: "Tilordnet oppgave til Z123456"
    v
+---------------------------------------+
| 2. Behandling startet                 |
| Status:       AAPEN                   |
| Oppgavetype:  Behandle sak             |
| Medarbeider:  Z123456                  |
+---------------------------------------+
    |
    | Send til attestering
    | Hendelse: "Du endret oppgavetypen til Attestering"
    | ENDRET: Oppgavetype Behandle sak -> Attestering
    | Kommentar: "Sendt til attestering"
    v
+---------------------------------------+
| 3. Sendt til attestering              |
| Status:       AAPEN                   |
| Oppgavetype:  Attestering              |
| Medarbeider:  Z123456                  |
+---------------------------------------+
    |
    | Start attestering
    | ENDRET: Ingen oppgavefelter
    | Ingen hendelse eller ny kommentar
    v
+---------------------------------------+
| 4. Attesteringssiden aapnet           |
| Status:       AAPEN                   |
| Oppgavetype:  Attestering              |
| Medarbeider:  Z123456                  |
+---------------------------------------+
    |
    | Iverksett -> ferdigstilling etter godkjent kvittering
    | Hendelse: "Oppgaven ble automatisk ferdigstilt"
    | ENDRET: Status AAPEN -> FERDIGSTILT
    | ENDRET: Medarbeider Z123456 -> Z654321
    | Kommentar: "Lukket av SU-app (Supplerende Stønad)"
    v
+---------------------------------------+
| 5. Oppgave ferdigstilt                |
| Status:       FERDIGSTILT             |
| Oppgavetype:  Attestering              |
| Medarbeider:  Z654321                  |
+---------------------------------------+
```

Medarbeideren beholdes ved første sending til attestering i det observerte
eksemplet. Årsaken i dagens klient er beskrevet under klientmerknadene; dette er
ikke en generell regel om at oppgaven alltid skal være tildelt saksbehandleren.

Samme oppgave brukes gjennom flyten. **Nye kommentarer legges til historikken;
tidligere kommentarer og opprinnelig beskrivelse beholdes.** Oppgave-ID,
saksnummer, journalpost, dokument, tildelt enhet, aktiv dato og frist beholdes
i eksemplet. Hvem som utførte siste handling, er et eget felt som oppdateres.

### Ferdigstilling

Vedtak med utbetaling ferdigstilles gjennom kvitteringsflyten etter en godkjent
kvittering fra Oppdrag. Lukking av oppgaven må derfor ikke likestilles med selve
klikket på «Iverksett». `FerdigstillVedtakService` lukker da med systembruker og
tildeler oppgaven til vedtakets attestant. Det finnes også lukking med innlogget
bruker.

I det observerte sluttresultatet var status `FERDIGSTILT`, oppgavetype `ATT`
(Attestering), behandlingstype `ae0034` (Søknad), behandlingstema `ab0431`
(SU - Ufør flyktning) og prioritet `NORM`. Siste handling var utført av
`su-se-bakover` som `AUTOMATISK_PROSESS`, uten registrert enhet for handlingen.
Det senere fullstendige oppgavesvaret viste at oppgaven fortsatt var tildelt
enhet 4815, men nå med attestanten som medarbeider. Søknadens journalpost,
søknadsdokument og opprinnelige oppgavebeskrivelse var beholdt, og alle tre
kommentarene lå i `kommentarer`. `beskrivelse` var `null`, mens
`beskrivelseAvOppgaven` inneholdt saksnummerteksten. Svaret viste også frist,
aktiv dato, versjon, registreringstidspunkt og ferdigstillingstidspunkt.
Versjon er ikke et fast nummer per behandlingssteg.

### Alternativ flyt ved underkjenning

Denne grenen er kontrollert mot kode og test, ikke observert i det innsendte
eksemplet. Den starter fra oppgaven til attestering, i stedet for å gå til
ferdigstilling. Her underkjenner attestanten `Z654321`.

```text
+---------------------------------------+
| Til attestering                       |
| Status:       AAPEN                   |
| Oppgavetype:  Attestering              |
| Medarbeider:  Z123456                  |
+---------------------------------------+
    |
    | Underkjenn
    | ENDRET: Oppgavetype Attestering -> Behandle sak
    | Tildeling settes til saksbehandler Z123456
    |   (allerede Z123456 i dette eksemplet)
    | Kommentar: "Behandling har blitt underkjent"
    v
+---------------------------------------+
| Tilbake til saksbehandling             |
| Status:       AAPEN                   |
| Oppgavetype:  Behandle sak             |
| Medarbeider:  Z123456                  |
+---------------------------------------+
    |
    | Videre saksbehandling -> send til attestering paa nytt
    | ENDRET: Oppgavetype Behandle sak -> Attestering
    | ENDRET: Medarbeider Z123456 -> Z654321
    |   (siste tidligere attestant)
    | Kommentar: "Sendt til attestering"
    v
+---------------------------------------+
| Til attestering paa nytt              |
| Status:       AAPEN                   |
| Oppgavetype:  Attestering              |
| Medarbeider:  Z654321                  |
+---------------------------------------+
```

**Underkjenning gjør mer enn å fylle ut beskrivelsen.** Oppdateringskallet sender
ny oppgavetype og tildelt ressurs sammen med kommentaren. Det sender ikke ny
status eller frist, og disse beholdes av klienten. Underkjenningsgrunnen og
attestantens fritekst lagres i behandlingens attesteringshistorikk; de sendes ikke
som del av underkjenningskommentaren til oppgaven.

### Alternativ flyt ved retur

Retur fra ansvarlig saksbehandler er en egen operasjon, ikke underkjenning.
Den tar behandlingen tilbake til forrige behandlingssteg:

```text
Foer retur                    Etter retur
Status:      AAPEN             Status:      AAPEN
Oppgavetype: Attestering  -->  Oppgavetype: Behandle sak
Medarbeider: Z123456           Medarbeider: Z123456

ENDRET: Oppgavetype Attestering -> Behandle sak
Tildeling settes til saksbehandler Z123456
Kommentar: "Behandling har blitt returnert"
```

Underkjenning, retur og ferdigstilling er alternative utfall, ikke tre
påfølgende steg. Ingen ny oppgave opprettes ved underkjenning, retur eller
ny sending til attestering.

## Historikk og kommentarer

Oppgavesvaret og visningen skiller mellom:

| Innhold | Oppgavesvaret | Visningen |
|---|---|---|
| Feltendringer | `endringslogg` | Hendelsesoverskrift og før-/etterverdier |
| Kommentarer | `kommentarer` | Tekst, tidspunkt og hvem som registrerte kommentaren |
| Opprinnelig beskrivelse | `beskrivelseAvOppgaven` i det innsendte svaret | Saksnummertekst og beskrivelsehistorikk |

Hendelsesoverskriftene i hovedflyten er fra endringsvisningen, ikke en del av
kommentarteksten. Kommentarene vises nyeste først. «Gjelder» viser
behandlingstemaet. Enhet 4815 var tildelt fra opprettelse, selv om enheten manglet
under «Registrert av».

Hver kommentar har `tekst`, `registrertTidspunkt`, `registrertAv` (type, ident
og navn), `registrertAvEnhet` og `registrertAvSystem`. I eksemplet er
tildelings- og attesteringskommentarene registrert på saksbehandleren og enhet
4815. Lukkekommentaren er registrert på `su-se-bakover` som automatisk prosess,
uten registrert enhet. Alle tre har `su-se-bakover` som registrerende system.

Klienten henter eksisterende oppgave og sender bare den nye teksten i
`kommentar.tekst`, ikke hele historikken. Hvis eksisterende beskrivelse er
`null`, sendes teksten som `beskrivelse` i stedet.

## Ordinær revurdering og klage

Disse bruker samme mønster for sending til attestering og underkjenning:

- Sending endrer typen til Attestering og tildeler siste tidligere attestant
  hvis en finnes. Ellers velges `IkkeTilordneRessurs`, men klienten utelater
  feltet og sender ikke en eksplisitt tømming av tildelingen. Se klientmerknadene.
- Underkjenning endrer typen til Behandle sak og tildeler behandlingens
  saksbehandler. Samme oppgave og opprinnelig beskrivelse beholdes.
- Revurdering bruker kommentarene `Sendt revurdering til attestering` og
  `Revurderingen er blitt underkjent`.
- Klage bruker kommentarene `Sendt klagen til attestering` og
  `Klagen er blitt underkjent`.
- Retur av revurdering bruker `Revurdering har blitt returnert`, typen Behandle
  sak og tildeling til saksbehandleren.
- Forhåndsvarsling av revurdering legger til `Forhåndsvarsel er sendt.` og
  tildeler oppgaven til den som utførte handlingen.

Klagens oppgave lukkes blant annet ved oversending til Klageinstansen og
iverksettelse av avvist klage, med attestanten som tildelt ressurs. Ved
ferdigstilling av omgjøringsklage lukkes den med saksbehandleren som tildelt
ressurs. Dette er ikke søknadens utbetalingskvitteringsflyt.

## Klientmerknader

### Ingen eksplisitt tømming av tildeling

Ved sending til attestering velger servicene siste tidligere attestant hvis en
finnes, ellers `IkkeTilordneRessurs`. Dette siste valget uttrykker at oppgaven skal
være uten tildelt ressurs, men dagens klient sender ikke en eksplisitt tømming:

1. `IkkeTilordneRessurs` mappes til `tilordnetRessurs = null`.
2. `EndreOppgaveRequest` har `@JsonInclude(JsonInclude.Include.NON_NULL)`.
3. Feltet utelates dermed fra den serialiserte oppdateringen.

I det observerte eksemplet beholdes saksbehandleren ved sending til attestering,
og medarbeideren endres først ved ferdigstilling. Dette gjelder den felles
klienten for søknadsbehandling, ordinær revurdering og klage.

### Oppgavefeil kan gi avvik fra behandlingens tilstand

Oppgaveoppdateringene ved start av søknadsbehandling, sending til attestering,
retur og underkjenning er ikke en garanti for samsvar mellom Gosys og
behandlingen: de aktuelle servicene kan logge en oppgavefeil og likevel
gjennomføre behandlingsendringen. Oppgaveklienten avviser oppdatering av en
allerede ferdigstilt oppgave.

## Kilder

<details>
<summary>Kode og eksisterende tester</summary>

- `domain/src/main/kotlin/no/nav/su/se/bakover/domain/oppgave/OppgaveConfig.kt`
- `client/src/main/kotlin/no/nav/su/se/bakover/client/oppgave/OppgaveHttpClient.kt`
- `client/src/main/kotlin/no/nav/su/se/bakover/client/oppgave/OppdaterOppgaveHttpClient.kt`
- `client/src/test/kotlin/no/nav/su/se/bakover/client/oppgave/OppdaterHttpClientTest.kt`
- `service/src/main/kotlin/no/nav/su/se/bakover/service/søknad/SøknadServiceImpl.kt`
- `service/src/main/kotlin/no/nav/su/se/bakover/service/søknadsbehandling/SøknadsbehandlingServiceImpl.kt`
- `service/src/test/kotlin/no/nav/su/se/bakover/service/søknadsbehandling/SøknadsbehandlingServiceUnderkjennTest.kt`
- `service/src/main/kotlin/no/nav/su/se/bakover/service/revurdering/RevurderingServiceImpl.kt`
- `service/src/main/kotlin/no/nav/su/se/bakover/service/klage/KlageServiceImpl.kt`
- `vedtak/application/src/main/kotlin/no/nav/su/se/bakover/vedtak/application/FerdigstillVedtakService.kt`
- `økonomi/application/src/main/kotlin/økonomi/application/kvittering/FerdigstillVedtakEtterMottattKvitteringKonsument.kt`
- Frontend: `SøknadOgSøknadsbehandlingKnapper` i
  `src/pages/saksbehandling/sakintro/åpneBehandlingerTabell/ÅpneBehandlingerTabell.tsx`,
  `src/pages/saksbehandling/attestering/Attestering.tsx` og
  `src/pages/saksbehandling/attestering/attesterSøknadsbehandling/AttesterSøknadsbehandling.tsx`
  i https://github.com/navikt/su-se-framover

</details>
