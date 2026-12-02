-- Dernière exécution de chaque récupération automatique (tarifs, essence, kilométrage, recharges),
-- qu'elle ait été planifiée ou forcée depuis l'écran.
CREATE TABLE synchro (
    source             VARCHAR(30) PRIMARY KEY,
    derniere_execution TIMESTAMPTZ  NOT NULL,
    succes             BOOLEAN      NOT NULL,
    message            VARCHAR(300)
);
