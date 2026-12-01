package fr.perso.zoe.renault;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Relevé automatique depuis la Zoé via le sidecar MyRenault (service interne, voir renault-sidecar/).
 *
 * @param actif  true pour activer les relevés (désactivé par défaut : il faut un sidecar configuré)
 * @param url    adresse du sidecar dans le réseau Docker (ex. http://renault-sidecar:8000)
 * @param jours  fenêtre d'historique des recharges relue à chaque passage
 */
@ConfigurationProperties("zoe.renault")
public record RenaultProperties(Boolean actif, String url, Integer jours) {

    public boolean estActif() {
        return actif != null && actif && url != null && !url.isBlank();
    }

    public int joursOuDefaut() {
        return jours == null || jours < 1 ? 30 : jours;
    }
}
