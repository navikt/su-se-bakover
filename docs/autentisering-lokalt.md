# Autentisering lokalt

su-se-framover tar seg av autentisering (backend for frontend (BFF)) og kaller su-se-bakover med on-behalf-of tokens (
per bruker).

Lokalt er [mock-oauth2-server](https://github.com/navikt/mock-oauth2-server) på http://localhost:4321 eneste utsteder
av tokens, slik Entra ID er i dev og prod. Den startes med `docker compose up` i su-se-framover, og oppsettet ligger i
su-se-framover sin [`.docker/mock-oauth2-config.json`](https://github.com/navikt/su-se-framover/blob/master/.docker/mock-oauth2-config.json).
Se [su-se-framover sin README](https://github.com/navikt/su-se-framover#mock-oauth2-server) for detaljer.

su-se-bakover verifiserer tokens likt lokalt og i Nais: signatur, issuer og audience mot
`AZURE_APP_WELL_KNOWN_URL` (lokalt `http://localhost:4321/default/.well-known/openid-configuration`), og
`NAVident`, `name` og `groups` leses fra tokenet. Det finnes ingen egne kodegrener for lokale tokens.
Stub-tokens fra testhjelperne (`JwtStub`) godtas bare når appen kjører med `RuntimeEnvironment.Test`, altså i tester.

## Innlogging fra frontend

Åpne su-se-framover på http://localhost:3000. Innloggingssiden til mock-oauth2-server har hurtigknapper for
saksbehandler (`Z990000`) og attestant (`Z990001`), og et felt for en annen NAV-ident. Identen blir både `sub` og
`NAVident`, og følger tokenet hele veien til su-se-bakover.

## Bytte saksbehandlerident (attestering)

Attestanten må være en annen enn saksbehandleren. For å attestere en sak du selv har sendt til attestering:

1. Behandle saken og send den til attestering.
2. Logg ut (`http://localhost:3000/oauth2/logout`).
3. Logg inn som attestant (`Z990001`) eller med en annen ident.
4. Attester saken.

Ingen kodeendring eller omstart trengs.

Innloggingen ligger i en sesjonscookie for `localhost:3000` som deles av alle vinduer i samme nettleserprofil.
Logger du inn med en annen ident i et nytt vindu, bytter også de åpne vinduene bruker. Vil du være saksbehandler og
attestant samtidig, bruk et inkognitovindu (eller en annen nettleserprofil) for den ene identen.

## Dev-rutene (LocalApplicationWithTestdata)

`LocalApplicationWithTestdata` legger til dev-ruter (`LocalTestDataRoutes`) som lager søknader og søknadsbehandlinger
ved å kalle den lokale appen over HTTP, slik frontend gjør. Rutene henter tokens fra mock-oauth2-server med
`client_credentials` og parameteren `nav_ident`, slik at saksbehandler og attestant får ulike identer.

mock-oauth2-server må derfor kjøre (`docker compose up` i su-se-framover) også når du bare bruker dev-rutene.

## Med innlogging i Azure

Ved behov for "ekte" innlogging mot Azure peker du su-se-bakover mot Azure i stedet for mock-oauth2-server. Det er
bare konfigurasjon; verifiseringen er den samme.
For at kall videre til andre tjenester skal fungere, må du i tillegg bytte ut Azure-stubben i `StubClientsBuilder.kt`
med en faktisk Azure-klient.

Legg inn følgende variabler i `.env` (se `.env.template` og `.env.azure.template`) eller i `Run Configuration` i
IntelliJ:

- AZURE_APP_CLIENT_ID
- AZURE_APP_WELL_KNOWN_URL
- AZURE_APP_CLIENT_SECRET

Disse hentes fra kjørende pod i det miljøet du vil teste mot, eller spør en fra teamet.
Merk: `AZURE_APP_CLIENT_SECRET` roteres automatisk.

Gruppene leses fra tokenet, så gruppe-ID-ene må stemme med miljøet. Sett `AZURE_GROUP_ATTESTANT`,
`AZURE_GROUP_SAKSBEHANDLER`, `AZURE_GROUP_VEILEDER`, `AZURE_GROUP_DRIFT` og `AZURE_GROUP_STATISTIKK` fra samme pod.
