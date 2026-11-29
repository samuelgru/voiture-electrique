package fr.perso.zoe.electricite;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Relevé automatique des tarifs réglementés de vente d'électricité (TRVE Bleu, option Heures pleines / Heures creuses).
 *
 * @param actif false pour désactiver le relevé (les tarifs restent saisissables à la main)
 * @param url   fichier CSV de l'historique publié par la CRE
 */
@ConfigurationProperties("zoe.electricite")
public record ElectriciteProperties(Boolean actif, String url) {

    public boolean estActif() {
        return actif == null || actif;
    }
}
