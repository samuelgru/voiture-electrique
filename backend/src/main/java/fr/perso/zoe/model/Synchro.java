package fr.perso.zoe.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Résultat de la dernière récupération automatique d'une source de données. Les sources propres à un véhicule
 * (kilométrage, recharges) sont suivies par véhicule ; les sources communes (tarifs, essence) utilisent {@link #COMMUN}.
 */
@Entity
@Table(name = "synchro")
@IdClass(Synchro.Cle.class)
public class Synchro {

    /** Valeur de {@code vehiculeId} pour une source qui n'appartient à aucun véhicule. */
    public static final long COMMUN = 0L;

    public static class Cle implements Serializable {
        private SourceSynchro source;
        private long vehiculeId;

        public Cle() {}

        public Cle(SourceSynchro source, long vehiculeId) {
            this.source = source;
            this.vehiculeId = vehiculeId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Cle c && source == c.source && vehiculeId == c.vehiculeId;
        }

        @Override
        public int hashCode() {
            return Objects.hash(source, vehiculeId);
        }
    }

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private SourceSynchro source;

    @Id
    @Column(name = "vehicule_id")
    private long vehiculeId = COMMUN;

    @Column(name = "derniere_execution", nullable = false)
    private Instant derniereExecution;

    @Column(nullable = false)
    private boolean succes;

    @Column(length = 300)
    private String message;

    public Synchro() {}

    public Synchro(SourceSynchro source, long vehiculeId, Instant derniereExecution, boolean succes, String message) {
        this.source = source;
        this.vehiculeId = vehiculeId;
        this.derniereExecution = derniereExecution;
        this.succes = succes;
        this.message = message;
    }

    public SourceSynchro getSource() { return source; }
    public long getVehiculeId() { return vehiculeId; }
    public Instant getDerniereExecution() { return derniereExecution; }
    public boolean isSucces() { return succes; }
    public String getMessage() { return message; }
}
