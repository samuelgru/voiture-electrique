package fr.perso.zoe.model;

/** Données récupérées automatiquement, avec la possibilité de forcer la récupération depuis l'écran. */
public enum SourceSynchro {
    /** Tarifs réglementés de l'électricité (CRE) */
    TARIFS,
    /** Prix mensuel du SP95-E10 */
    ESSENCE,
    /** Kilométrage depuis la Zoé (MyRenault) */
    KILOMETRAGE,
    /** Recharges depuis la Zoé (MyRenault) */
    RECHARGES
}
