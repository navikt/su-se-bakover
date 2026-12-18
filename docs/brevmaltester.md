# Tester av brevmaler

Malene bygger et markup-tre (`PdfBestilling`) som pdf-bygger gjør om til PDF. Testene ligger i
`service/src/test/kotlin/no/nav/su/se/bakover/service/brev/maltest/` og er delt i tre lag. Ingen av dem
sammenligner hele brevteksten; ordlyden er godkjent faglig.

| Lag | Testklasse | Docker | Sjekker |
|---|---|---|---|
| Felles egenskaper | `MalEgenskapTest` | Nei | Egenskaper som skal gjelde for alle maler og alt innhold |
| Funksjon per mal | `funksjon/*MalTest` | Nei | Det mottakeren får beskjed om i maler med logikk |
| Rendering | `MalRenderTest` | Ja | At pdf-bygger godtar bestillingen og at innsendt tekst kommer gjennom |

## Felles egenskaper

Hver mal har ett eller flere eksempler i `MalEksempler.kt`. Et eksempel oppgir to typede forventninger:

- **Saksinformasjon:** hvilke personalia som skal stå i topptekst eller saksinformasjon, eller `null` når
  malen bevisst ikke viser saksinformasjon (søknad, kontrollnotat og skattegrunnlag).
- **Innsendt tekst:** feltet med tekst saksbehandler eller veileder har skrevet, for eksempel `fritekst` eller
  `begrunnelse`.

Egenskapene E1–E8 kjøres først på grensetilfellene (eksempelet, alt tomt og alt fullt) og deretter på
200 tilfeldige kombinasjoner:

| Egenskap | Sjekker |
|---|---|
| E1 | Malen lager en bestilling uten å feile |
| E2 | Samme innhold gir lik bestilling |
| E3 | Ingen tomme blokker, linjeskift først eller sist i et avsnitt eller overskrifter uten innhold |
| E4 | Tabellradene har like mange celler som kolonner |
| E5 | Ingen `null` eller `toString()` i teksten, tabelloverskrifter inkludert |
| E6 | Saksinformasjonen finnes og samsvarer med personalia, eller mangler når malen ikke skal ha den |
| E7 | Innsendt tekst står i brevet i samme rekkefølge, og hver linje står like mange ganger som i den innsendte teksten |
| E8 | Bestillingen kan serialiseres slik klienten gjør |

Generatoren i `MalVariasjoner.kt` varierer bare det eksempelet allerede har: `null` og tomme lister forblir
tomme. Lister med enum-verdier, som avslags- og opphørsgrunner, får andre verdier enn eksempelet, og fullt
innhold tar med alle verdiene. En gren eksempelet låser fast, dekkes med et eget eksempel eller en typet
generator, slik søknad gjør i `Søknadsvarianter.kt`. Feiler en konstruktør under variasjonen, stopper testen
med type og felt.

Kompletthetstesten krever et eksempel for hver malklasse og for variantene som deler klasse, men gir et
vesentlig annet brev: søknad per sakstype, klage og tilbakekreving for bruker og dødsbo, og vedtak om
tilbakekreving med og uten krav.

### Påkrevd innsendt tekst

Noen maler har en fast overskrift over friteksten. Der avviser backend tom eller blank fritekst før brevet
lages, og eksempelet har `innsendtTekstPåkrevd = true`. Generatoren gir da bare tekst med innhold, og E3
forventer at overskriften alltid har noe under seg. Dette gjelder forhåndsvarsel og vedtaksbrev om
tilbakekreving. Sett flagget bare når valideringen faktisk finnes. Ellers skal malen tåle tom tekst.

Forhåndsvisning valideres ikke, slik at saksbehandler kan se brevet før teksten er skrevet.

## Funksjon per mal

Når en feil kan endre hva mottakeren får beskjed om, skal malen ha en egen funksjonstest på markup-treet.
Testen sjekker utfall i tittelen, forventede vedlegg og at beløp står i riktig sammenheng, med forskjellige
verdier for beløp som kan byttes om. Den sjekker også det mottakeren har krav på å se, som rett til innsyn,
datoer brevet viser til og hvem som har signert. Testene ligger i `maltest/funksjon/`:

- `VedtaksbrevTilbakekrevingMalTest`: bruker som skal betale, bruker som slipper og dødsbo som skal betale
- `ForhåndsvarselTilbakekrevingMalTest`: bruker, dødsbo og varsel uten kravgrunnlag
- `KlageMalTest`: tittel, adressat og rettigheter for bruker og dødsbo, klagedato og signatur
- `SkattegrunnlagMalTest`: år der skattegrunnlaget finnes, men ikke har poster

Hjelpefunksjonene i `MarkupTre.kt` (`tittel()`, `vedleggstitler()`, `avsnittMed()`, `tabellrader()`,
`tekst()` og `signerende()`) gjør slike tester korte. Signaturfeltet i et brev er ikke en del av `tekst()`.

## Rendering

`MalRenderTest` sender eksempelet, tom, full og én tilfeldig variant med fast seed til pdf-bygger i en
testcontainer:

- **E9:** pdf-bygger godtar bestillingen, og PDF-en kan åpnes og har minst én side.
- **E10:** malen får innsendt tekst med fire sporingsmerker og vanskelige tegn. Merkene skal stå i rekkefølge,
  og tegnene skal stå i rekkefølge rett etter sitt eget merke i PDF-teksten.

Testen garanterer ikke at resten av brevteksten er riktig plassert i PDF-en. Rekkefølge og gjentakelser
sjekkes i markup-treet (E7), der det er billig og presist.

pdf-bygger lager PDF-en med Typst. `MalRenderTest` sender fire bestillinger samtidig, og hver test venter på
sitt eget svar. Tiden per test i testrapporten er derfor ventetid.

`PdfByggerExtension` følger `pdf-bygger:main`. I CI (`CI=true`) hentes alltid nyeste bilde. Lokalt hentes det
bare når det mangler eller ble bygget for mer enn et døgn siden. Kjør `docker pull
ghcr.io/navikt/pensjonsbrev/pdf-bygger:main` for å teste mot nyeste versjon med en gang. Produksjon bruker
pdf-bygger som pensjonsbrev deployer selv, så testen skal oppdage det om en ny versjon ikke lenger godtar
bestillingene våre. Blir `MalRenderTest` rød i CI uten endringer hos oss, er det derfor et signal om at
produksjon også kan være berørt. Testklassene som bruker containeren, deler `@ResourceLock(PDF_BYGGER_RESSURS)`.

## Ny eller endret mal

1. Legg til et eksempel i `MalEksempler.kt` med forventet saksinformasjon og innsendt tekst. Kompletthetstesten
   feiler ellers.
2. Har malen grener som endrer budskapet, skriv en funksjonstest i `funksjon/` og legg varianten til i
   kompletthetstesten.
3. Kjør testene:

```sh
./gradlew :service:test --tests '*maltest*'
```

`MalRenderTest` krever Docker. Se `feilsoking.md` ved problemer med testcontainere.
