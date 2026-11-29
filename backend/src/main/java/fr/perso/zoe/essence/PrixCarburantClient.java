package fr.perso.zoe.essence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Interroge l'open data data.economie.gouv.fr (flux instantané des prix des carburants) :
 * moyenne du prix du SP95-E10 sur les stations d'un département.
 * Ne transmet aucune donnée de l'application : seul le code du département part dans la requête.
 */
@Component
public class PrixCarburantClient {

    private static final Logger log = LoggerFactory.getLogger(PrixCarburantClient.class);

    private final RestClient client;
    private final EssenceProperties props;

    @Autowired
    public PrixCarburantClient(EssenceProperties props) {
        this(props, RestClient.builder().requestFactory(fabrique()));
    }

    /** Constructeur pour les tests (RestClient.Builder lié à un faux serveur). */
    PrixCarburantClient(EssenceProperties props, RestClient.Builder builder) {
        this.props = props;
        this.client = builder.build();
    }

    private static SimpleClientHttpRequestFactory fabrique() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10));
        f.setReadTimeout(Duration.ofSeconds(30));
        return f;
    }

    record Reponse(List<Ligne> results) {}

    record Ligne(Double prix, Long nb) {}

    /** Prix moyen du litre de SP95-E10 (arrondi au millième), vide si indisponible ou non fiable. */
    public Optional<Double> prixMoyenE10() {
        Reponse reponse = client.get()
                .uri(props.url() + "?select={select}&where={where}&limit=1",
                        "avg(e10_prix) as prix, count(e10_prix) as nb",
                        "code_departement=\"" + props.departement() + "\" and e10_prix is not null")
                .retrieve()
                .body(Reponse.class);
        if (reponse == null || reponse.results() == null || reponse.results().isEmpty()) {
            log.warn("Prix carburants : réponse vide");
            return Optional.empty();
        }
        Ligne ligne = reponse.results().get(0);
        if (ligne.prix() == null || ligne.nb() == null) {
            log.warn("Prix carburants : aucun prix E10 pour le département {}", props.departement());
            return Optional.empty();
        }
        if (ligne.nb() < props.stationsMiniOuDefaut()) {
            log.warn("Prix carburants : seulement {} station(s) pour le département {}, moyenne ignorée",
                    ligne.nb(), props.departement());
            return Optional.empty();
        }
        // Garde-fou contre une donnée aberrante (€/L)
        if (!(ligne.prix() > 0.5 && ligne.prix() < 5)) {
            log.warn("Prix carburants : moyenne aberrante ({} €/L), ignorée", ligne.prix());
            return Optional.empty();
        }
        return Optional.of(Math.round(ligne.prix() * 1000) / 1000.0);
    }
}
