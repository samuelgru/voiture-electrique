package fr.perso.zoe.renault;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Interroge le sidecar MyRenault (lecture seule). Aucune donnée de l'application n'est transmise. */
@Component
public class RenaultClient {

    /**
     * Recharge terminée, dates en UTC ; {@code kwh} et les niveaux de batterie (en %, 0 à 100) peuvent être absents.
     */
    public record ChargeRenault(Instant start, Instant end, Double kwh,
                                @JsonProperty("start_level") Double niveauDebut,
                                @JsonProperty("end_level") Double niveauFin) {}

    record Kilometrage(Double km) {}

    record Charges(List<ChargeRenault> charges) {}

    private final RestClient client;

    @Autowired
    public RenaultClient(RenaultProperties props) {
        this(props, RestClient.builder().requestFactory(fabrique()));
    }

    /** Constructeur pour les tests (RestClient.Builder lié à un faux serveur). */
    RenaultClient(RenaultProperties props, RestClient.Builder builder) {
        this.client = builder.baseUrl(props.url() == null ? "" : props.url()).build();
    }

    private static SimpleClientHttpRequestFactory fabrique() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10));
        // la première requête inclut la connexion à MyRenault
        f.setReadTimeout(Duration.ofSeconds(90));
        return f;
    }

    /** Kilométrage actuel du compteur, ou null si indisponible. */
    public Double kilometrage() {
        Kilometrage k = client.get().uri("/mileage").retrieve().body(Kilometrage.class);
        return k == null ? null : k.km();
    }

    /** Recharges terminées sur les {@code jours} derniers jours (ordre non garanti). */
    public List<ChargeRenault> recharges(int jours) {
        Charges c = client.get().uri("/charges?days={j}", jours).retrieve().body(Charges.class);
        return c == null || c.charges() == null ? List.of() : c.charges();
    }
}
