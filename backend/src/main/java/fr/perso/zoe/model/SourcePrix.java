package fr.perso.zoe.model;

/** Origine d'un prix (essence ou tarif d'électricité). */
public enum SourcePrix {
    /** Saisi dans l'application ou importé depuis Excel. */
    MANUEL,
    /** Relevé automatiquement (open data : prix des carburants, historique des tarifs réglementés de la CRE). */
    AUTO
}
