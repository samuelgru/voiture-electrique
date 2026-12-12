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

    /** Véhicule du compte MyRenault ; la marque et le modèle servent à nommer un véhicule découvert automatiquement. */
    public record VehiculeRenault(String vin, String brand, String model) {}

    record Vehicules(List<VehiculeRenault> vehicles) {}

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

    /** Véhicules du compte MyRenault (limités à RENAULT_VIN côté sidecar s'il est renseigné). */
    public List<VehiculeRenault> vehicules() {
        Vehicules v = client.get().uri("/vehicles").retrieve().body(Vehicules.class);
        return v == null || v.vehicles() == null ? List.of() : v.vehicles();
    }

    /** Kilométrage actuel du compteur du véhicule (VIN), ou null si indisponible. */
    public Double kilometrage(String vin) {
        Kilometrage k = client.get().uri("/mileage?vin={vin}", vin).retrieve().body(Kilometrage.class);
        return k == null ? null : k.km();
    }

    /** Recharges terminées du véhicule (VIN) sur les {@code jours} derniers jours (ordre non garanti). */
    public List<ChargeRenault> recharges(String vin, int jours) {
        Charges c = client.get().uri("/charges?vin={vin}&days={j}", vin, jours).retrieve().body(Charges.class);
        return c == null || c.charges() == null ? List.of() : c.charges();
    }
}
