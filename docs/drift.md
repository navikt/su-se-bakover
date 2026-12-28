# Drift

## Kubernetes

Et par ting du må gjøre hvis du har lyst til å gjøre noe snacks i kubernetes.

1. Du må ha nais-cli - https://docs.nais.io/cli/
2. Du må også ha gcloud-cli (kanskje?) - https://cloud.google.com/sdk/docs/install
3. log inn i gcloud - `gcloud auth login --update-adc`
4. Kjør `nais kubeconfig` - Dette vil hente ned alle Clusterene.
    1. merk: Kjør `nais kubeconfig -io` for å hente on-prem clusters også (dev-gcp/prod-gcp)
5. Sett context du hr lyst til å bruke
    1. for eksempel: `kubectl config use-context dev-gcp`
    2. Hvis du må sette namespace i tillegg: `kubectl config set-context --current --namespace=supstonad`
6. Nå skal du kunne kjøre `kubectl get pods` og få listet alle podene våre

Tilkobling til databasen i preprod/prod er beskrevet i [Database](database.md#koble-til-database-i-preprodprod).

## Metrics

Vi eksponerer Prometheus-kompatible metrikker på `/metrics` via Micrometer.
NAIS scraper disse, og de er tilgjengelige i Grafana via Mimir.
Se https://doc.nais.io/observability/metrics.

## Alerts

`alerts.yml` deployes automatisk vha. `.github/workflows/alerts-deploy-gcp.yml` og
benytter [Prometheus Query Language](https://prometheus.io/docs/prometheus/latest/querying/basics/) for å sette opp
alerts basert på metrikker.
Dette skal fungere videre med Mimir.
Se https://doc.nais.io/observability/alerts.

### Utforske metrikker

Bruk Grafana Explore og datakilden `Metrics`.
For nye dashboards bør `Metrics` brukes.
Ved spørringer på tvers av clustere brukes labelen `k8s_cluster_name`.

### Se alerts

Bruk NAIS Console for oversikt over alerts.

### Administrere alarmer

* List alarmer: `kubectl --namespace=supstonad get alerts`
* Vis detaljer: `kubectl --namespace=supstonad describe alert su-se-bakover`
* Slett alarm: `kubectl --namespace=supstonad delete alert su-se-bakover`
* Rull ut endringer i `alerts.yml` manuelt med `.github/workflows/alerts-deploy-gcp.yml`.
  Denne workflowen ruller ut til både `dev-gcp` og `prod-gcp`.

## IBM MQ for utbetaling og avstemming

Velg testmiljø før du inspiserer meldinger. Vertsnavn, køer, kanal og købehandler står
i manifestet: `.nais/dev-gcp.yaml` for ordinært utviklingsmiljø (Q2) og
`.nais/dev-gcp-q1.yaml` for Q1. Simulering går via Oppdrag-proxyen, ikke via IBM MQ.

I testmiljøene kan du bruke https://github.com/jmstoolbox/jmstoolbox for å
administrere meldinger, for eksempel flytte dem fra backoff-køen til hovedkøen.

* Bruk vertsnavnet og kønavnet fra manifestet for miljøet du skal jobbe i.
* Hent brukernavn og passord fra Vault: https://vault.adeo.no/ui/vault/secrets/serviceuser/show/dev/srvsupstonad
* Bruk `MQ_CHANNEL` og `MQ_QUEUE_MANAGER` fra samme manifest.
* Finn riktig IBM MQ-driver: https://github.com/jmstoolbox/jmstoolbox/wiki/2.1-Setup-for-IBM-MQ
