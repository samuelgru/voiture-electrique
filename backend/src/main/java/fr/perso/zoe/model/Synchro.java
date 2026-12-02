package fr.perso.zoe.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Résultat de la dernière récupération automatique d'une source de données. */
@Entity
@Table(name = "synchro")
public class Synchro {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private SourceSynchro source;

    @Column(name = "derniere_execution", nullable = false)
    private Instant derniereExecution;

    @Column(nullable = false)
    private boolean succes;

    @Column(length = 300)
    private String message;

    public Synchro() {}

    public Synchro(SourceSynchro source, Instant derniereExecution, boolean succes, String message) {
        this.source = source;
        this.derniereExecution = derniereExecution;
        this.succes = succes;
        this.message = message;
    }

    public SourceSynchro getSource() { return source; }
    public Instant getDerniereExecution() { return derniereExecution; }
    public boolean isSucces() { return succes; }
    public String getMessage() { return message; }
}
