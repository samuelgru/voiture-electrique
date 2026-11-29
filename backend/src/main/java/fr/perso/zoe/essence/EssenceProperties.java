package fr.perso.zoe.essence;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Relevé automatique mensuel du prix du SP95-E10 (open data « Prix des carburants en France »).
 *
 * @param actif         false pour désactiver le scheduler (le prix reste saisissable à la main)
 * @param departement   code du département dont on fait la moyenne (ex. 35 pour l'Ille-et-Vilaine)
 * @param url           point d'accès « records » du jeu de données
 * @param stationsMini  nombre minimal de stations pour accepter une moyenne
 */
@ConfigurationProperties("zoe.essence")
public record EssenceProperties(Boolean actif, String departement, String url, Integer stationsMini) {

    public boolean estActif() {
        return actif == null || actif;
    }

    public int stationsMiniOuDefaut() {
        return stationsMini == null ? 5 : stationsMini;
    }
}
