-- 1. Kontroller at den manuelle oppryddingen er ferdig. Migreringen sletter ingen rader.
-- Lås tabellene så import, konvertering og revurdering ikke endres mens nøklene byttes.
LOCK TABLE historisk_import, historisk_alder_projeksjon, historisk_infotrygd_revurdering IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF (SELECT count(*) FROM historisk_alder_projeksjon) > 1 THEN
        RAISE EXCEPTION 'Rydd opp i historiske aldersprojeksjoner manuelt før migrering: høyst én kan beholdes';
    END IF;

    IF EXISTS (SELECT 1 FROM historisk_alder_projeksjon WHERE status = 'PÅGÅR') THEN
        RAISE EXCEPTION 'Historisk alderskonvertering må være avsluttet før migrering';
    END IF;

    IF EXISTS (SELECT 1 FROM historisk_alder_projeksjon WHERE dry_run) THEN
        RAISE EXCEPTION 'En prøvekjøring kan ikke beholdes som historisk aldersprojeksjon';
    END IF;
END $$;

-- Med høyst én projeksjon trenger oppslag ikke lenger å velge den nyeste.
DROP FUNCTION siste_fullførte_historiske_alder_projeksjon();

-- 2. Kopier import_id fra projeksjonen hver revurdering allerede bruker.
-- Først når koblingen er flyttet, fjerner vi projeksjon_id og krever import_id.
-- Revurderingens egen id endres ikke, så iverksatte vedtak peker fortsatt på samme revurdering.
ALTER TABLE historisk_infotrygd_revurdering ADD COLUMN import_id UUID;

UPDATE historisk_infotrygd_revurdering r
SET import_id = p.import_id
FROM historisk_alder_projeksjon p
WHERE p.id = r.projeksjon_id;

ALTER TABLE historisk_infotrygd_revurdering
    DROP COLUMN projeksjon_id,
    ALTER COLUMN import_id SET NOT NULL;

-- 3. Fjern de gamle koblingene før projeksjonen mister sin egen id. Bare stønaden
-- trenger import_id for å peke på projeksjonen. Vedtak og månedsbeløp følger den via foreldreraden.
ALTER TABLE historisk_alder_manedsbelop
    DROP COLUMN projeksjon_id,
    DROP COLUMN import_id;

ALTER TABLE historisk_alder_vedtak
    DROP COLUMN projeksjon_id,
    DROP COLUMN import_id;

ALTER TABLE historisk_alder_stonad DROP COLUMN projeksjon_id;

-- Bruk råimportens id som primærnøkkel for projeksjonen. Sperr sletting av råimporten
-- mens projeksjonen bruker den. Behold sjekken av antall stønader uten prøvekjøringsgrensen.
ALTER TABLE historisk_alder_projeksjon
    DROP COLUMN id,
    DROP COLUMN dry_run,
    DROP COLUMN maks_antall_stonader,
    DROP CONSTRAINT historisk_alder_projeksjon_import_id_fkey,
    ADD PRIMARY KEY (import_id),
    ADD FOREIGN KEY (import_id) REFERENCES historisk_import (id) ON DELETE RESTRICT,
    ADD CHECK (antall_stonader >= 0);

DROP INDEX historisk_alder_projeksjon_kun_en_paagaaende;
DROP INDEX historisk_alder_projeksjon_import;

-- Alle rader får indeksnøkkelen true. En unik indeks på den nøkkelen tillater
-- høyst én rad totalt, også når to ulike importer konverteres samtidig.
CREATE UNIQUE INDEX historisk_alder_projeksjon_kun_en ON historisk_alder_projeksjon ((true));

-- Konvertering må kunne se at sletting av en råimport har startet, selv mellom slettebatcher.
ALTER TABLE historisk_import ADD COLUMN slettes BOOLEAN NOT NULL DEFAULT false;

-- 4. Koble revurderingen til projeksjonen, ikke bare råimporten.
-- En revurdering sperrer dermed sletting av projeksjonen den bruker.
ALTER TABLE historisk_infotrygd_revurdering
    ADD FOREIGN KEY (import_id) REFERENCES historisk_alder_projeksjon (import_id) ON DELETE RESTRICT;

CREATE INDEX ON historisk_infotrygd_revurdering (import_id);

-- 5. Koble månedsbeløp til vedtak, vedtak til stønad og stønad til projeksjon.
-- Stønad- og vedtak-id var unike innenfor projeksjonen og kan brukes alene når det bare finnes én.
-- Ved sletting av en ubrukt projeksjon følger bare de konverterte radene i denne kjeden med.
ALTER TABLE historisk_alder_stonad
    ADD PRIMARY KEY (stonad_id),
    ADD FOREIGN KEY (import_id) REFERENCES historisk_alder_projeksjon (import_id) ON DELETE CASCADE;

ALTER TABLE historisk_alder_vedtak
    ADD PRIMARY KEY (vedtak_id),
    ADD FOREIGN KEY (stonad_id) REFERENCES historisk_alder_stonad (stonad_id) ON DELETE CASCADE;

ALTER TABLE historisk_alder_manedsbelop
    ADD FOREIGN KEY (vedtak_id) REFERENCES historisk_alder_vedtak (vedtak_id) ON DELETE CASCADE;

CREATE INDEX ON historisk_alder_vedtak (stonad_id);
CREATE INDEX ON historisk_alder_manedsbelop (vedtak_id, fra_og_med, til_og_med);
