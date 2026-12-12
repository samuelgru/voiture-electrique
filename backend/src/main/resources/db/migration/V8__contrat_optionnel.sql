-- Le contrat de location devient optionnel (véhicule acheté, ou contrat sans forfait kilométrique).
-- Restent obligatoires : contrat_debut (début du suivi), km_debut et conso_essence_l100.
ALTER TABLE parametres ALTER COLUMN contrat_duree_ans DROP NOT NULL;
ALTER TABLE parametres ALTER COLUMN contrat_km        DROP NOT NULL;
ALTER TABLE parametres ALTER COLUMN penalite_par_km   DROP NOT NULL;
