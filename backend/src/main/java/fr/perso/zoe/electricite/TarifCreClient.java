package fr.perso.zoe.electricite;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Lit l'historique des tarifs réglementés (TRVE Bleu, option HP/HC) publié en open data par la CRE.
 * Le prix du kWh ne dépend pas de la puissance souscrite : on prend la première ligne de la date en vigueur.
 * Prix TTC, comme ceux saisis dans l'application. Ne transmet aucune donnée de l'application.
 */
@Component
public class TarifCreClient {

    private static final Logger log = LoggerFactory.getLogger(TarifCreClient.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Tarif officiel en vigueur à partir de {@code dateDebut} (€/kWh TTC). */
    public record TarifOfficiel(LocalDate dateDebut, double prixHc, double prixHp) {}

    private final RestClient client;
    private final ElectriciteProperties props;

    @Autowired
    public TarifCreClient(ElectriciteProperties props) {
        this(props, RestClient.builder().requestFactory(fabrique()));
    }

    /** Constructeur pour les tests (RestClient.Builder lié à un faux serveur). */
    TarifCreClient(ElectriciteProperties props, RestClient.Builder builder) {
        this.props = props;
        this.client = builder.build();
    }

    private static SimpleClientHttpRequestFactory fabrique() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10));
        f.setReadTimeout(Duration.ofSeconds(30));
        return f;
    }

    /** Dernier tarif dont la date de début est ≤ aujourd'hui ; vide si le fichier est indisponible ou illisible. */
    public Optional<TarifOfficiel> tarifEnVigueur(LocalDate aujourdhui) {
        byte[] octets = client.get().uri(props.url()).retrieve().body(byte[].class);
        if (octets == null || octets.length == 0) {
            log.warn("Tarifs électricité : fichier vide");
            return Optional.empty();
        }
        return analyser(new String(octets, StandardCharsets.UTF_8), aujourdhui);
    }

    static Optional<TarifOfficiel> analyser(String csv, LocalDate aujourdhui) {
        List<String> lignes = new ArrayList<>(Arrays.asList(csv.replace("﻿", "").split("\\r?\\n")));
        lignes.removeIf(String::isBlank);
        if (lignes.isEmpty()) return Optional.empty();
        List<String> entete = Arrays.asList(lignes.get(0).trim().split(";", -1));
        int iDate = entete.indexOf("DATE_DEBUT");
        int iHc = entete.indexOf("PART_VARIABLE_HC_TTC");
        int iHp = entete.indexOf("PART_VARIABLE_HP_TTC");
        if (iDate < 0 || iHc < 0 || iHp < 0) {
            log.warn("Tarifs électricité : colonnes attendues introuvables, format du fichier modifié ?");
            return Optional.empty();
        }
        TarifOfficiel meilleur = null;
        for (String ligne : lignes.subList(1, lignes.size())) {
            String[] c = ligne.split(";", -1);
            try {
                LocalDate debut = LocalDate.parse(c[iDate].trim(), DATE);
                if (debut.isAfter(aujourdhui) || (meilleur != null && !debut.isAfter(meilleur.dateDebut()))) continue;
                double hc = Double.parseDouble(c[iHc].trim().replace(',', '.'));
                double hp = Double.parseDouble(c[iHp].trim().replace(',', '.'));
                // Garde-fou contre une donnée aberrante (€/kWh)
                if (!(hc > 0.05 && hc < 1 && hp > 0.05 && hp < 1)) {
                    log.warn("Tarifs électricité : prix aberrants au {} (HC {} / HP {}), ligne ignorée", debut, hc, hp);
                    continue;
                }
                meilleur = new TarifOfficiel(debut, hc, hp);
            } catch (DateTimeParseException | NumberFormatException | ArrayIndexOutOfBoundsException e) {
                // ligne illisible : ignorée
            }
        }
        return Optional.ofNullable(meilleur);
    }
}
