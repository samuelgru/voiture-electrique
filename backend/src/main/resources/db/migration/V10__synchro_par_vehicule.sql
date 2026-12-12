-- Dernière récupération automatique : les sources propres à un véhicule (kilométrage, recharges) sont suivies
-- par véhicule ; les sources communes (tarifs, essence) gardent vehicule_id = 0.
ALTER TABLE synchro ADD COLUMN vehicule_id BIGINT NOT NULL DEFAULT 0;
UPDATE synchro SET vehicule_id = (SELECT MIN(id) FROM vehicule) WHERE source IN ('KILOMETRAGE', 'RECHARGES');
ALTER TABLE synchro DROP CONSTRAINT synchro_pkey;
ALTER TABLE synchro ADD PRIMARY KEY (source, vehicule_id);
