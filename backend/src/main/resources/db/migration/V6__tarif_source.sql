-- Origine d'un tarif d'électricité : MANUEL (saisi ou importé) ou AUTO (relevé de l'historique officiel de la CRE).
-- Les tarifs existants sont tous manuels.
ALTER TABLE tarif ADD COLUMN source VARCHAR(10) NOT NULL DEFAULT 'MANUEL';
