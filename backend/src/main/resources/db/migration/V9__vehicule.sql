-- Plusieurs véhicules : le contrat et les réglages de comparaison essence quittent la table "parametres"
-- (ligne unique) pour une table "vehicule". Les recharges et les relevés kilométriques sont rattachés à un véhicule.
-- Les tarifs d'électricité, les prix de l'essence et les lieux de recharge restent communs à tous les véhicules.
CREATE TABLE vehicule (
    id                    BIGSERIAL PRIMARY KEY,
    nom                   VARCHAR(100)     NOT NULL,
    vin                   VARCHAR(17)      UNIQUE,
    contrat_debut         DATE             NOT NULL,
    contrat_duree_ans     INTEGER,
    contrat_km            INTEGER,
    km_debut              INTEGER          NOT NULL,
    penalite_par_km       DOUBLE PRECISION,
    conso_essence_l100    DOUBLE PRECISION NOT NULL
);

-- Le véhicule existant (la Zoé) reprend les paramètres actuels ; son VIN sera renseigné par la découverte
-- automatique depuis le compte MyRenault, ou à la main.
INSERT INTO vehicule (nom, contrat_debut, contrat_duree_ans, contrat_km, km_debut, penalite_par_km, conso_essence_l100)
SELECT 'Zoé', contrat_debut, contrat_duree_ans, contrat_km, km_debut, penalite_par_km, conso_essence_l100
FROM parametres
ORDER BY id
LIMIT 1;

ALTER TABLE recharge ADD COLUMN vehicule_id BIGINT REFERENCES vehicule (id);
UPDATE recharge SET vehicule_id = (SELECT MIN(id) FROM vehicule);
ALTER TABLE recharge ALTER COLUMN vehicule_id SET NOT NULL;
DROP INDEX idx_recharge_debut;
CREATE INDEX idx_recharge_vehicule_debut ON recharge (vehicule_id, debut);

ALTER TABLE releve_km ADD COLUMN vehicule_id BIGINT REFERENCES vehicule (id);
UPDATE releve_km SET vehicule_id = (SELECT MIN(id) FROM vehicule);
ALTER TABLE releve_km ALTER COLUMN vehicule_id SET NOT NULL;
ALTER TABLE releve_km DROP CONSTRAINT releve_km_date_releve_key;
ALTER TABLE releve_km ADD CONSTRAINT releve_km_vehicule_date_key UNIQUE (vehicule_id, date_releve);

DROP TABLE parametres;
