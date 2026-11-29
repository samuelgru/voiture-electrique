-- Le prix de l'essence sort du tableau des tarifs d'électricité : table dédiée, applicable à partir de date_effet.
-- source : MANUEL (saisi ou importé) ou AUTO (relevé mensuel automatique par le scheduler).
CREATE TABLE prix_essence (
    id          BIGSERIAL PRIMARY KEY,
    date_effet  DATE             NOT NULL UNIQUE,
    prix_litre  DOUBLE PRECISION NOT NULL,
    source      VARCHAR(10)      NOT NULL DEFAULT 'MANUEL'
);

-- Reprise de l'historique : un prix par date d'effet de tarif existante (valeurs inchangées,
-- donc la synthèse donne le même résultat qu'avant la migration).
INSERT INTO prix_essence (date_effet, prix_litre, source)
SELECT date_effet, prix_essence, 'MANUEL' FROM tarif;

ALTER TABLE tarif DROP COLUMN prix_essence;
