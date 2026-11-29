package fr.perso.zoe.model;

/** Origine d'un prix de l'essence. */
public enum SourcePrix {
    /** Saisi dans l'application ou importé depuis Excel. */
    MANUEL,
    /** Relevé automatiquement chaque mois (open data des prix des carburants). */
    AUTO
}
