-- Korriger klager knyttet til ordinære vedtak
UPDATE sak_statistikk AS statistikk
set relatert_behandling_id = coalesce(
         behandling_vedtak.søknadsbehandlingid,
         behandling_vedtak.revurderingid,
         behandling_vedtak.reguleringid,
         behandling_vedtak.klageid
     ),
    id_sekvens = DEFAULT,
    teknisk_tid = now()
FROM klage
JOIN behandling_vedtak
    ON behandling_vedtak.vedtakid = klage.vedtakid
    AND behandling_vedtak.sakid = klage.sakid
WHERE klage.id = statistikk.behandling_id
    AND klage.sakid = statistikk.sak_id
    AND statistikk.behandling_type = 'KLAGE'
    AND statistikk.relatert_behandling_id IS NULL
    AND klage.infotrygdsakid IS NULL
    AND coalesce(
        behandling_vedtak.søknadsbehandlingid,
        behandling_vedtak.revurderingid,
        behandling_vedtak.reguleringid,
        behandling_vedtak.klageid
    ) IS NOT NULL;

-- Korriger klager knyttet til tilbakekreving
UPDATE sak_statistikk AS statistikk
SET relatert_behandling_id =
        (hendelse.data ->> 'behandlingsId')::uuid,
    id_sekvens = DEFAULT,
    teknisk_tid = now()
FROM klage
JOIN hendelse
    ON hendelse.type = 'IVERKSATT_TILBAKEKREVINGSBEHANDLING'
    AND hendelse.sakid = klage.sakid
    AND (hendelse.data ->> 'vedtakId')::uuid = klage.vedtakid
WHERE klage.id = statistikk.behandling_id
    AND klage.sakid = statistikk.sak_id
    AND statistikk.behandling_type = 'KLAGE'
    AND statistikk.relatert_behandling_id IS NULL
    AND klage.infotrygdsakid IS NULL
    AND (hendelse.data ->> 'behandlingsId') IS NOT NULL;