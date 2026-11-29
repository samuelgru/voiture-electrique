package fr.perso.zoe.model;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Prix du litre d'essence (SP95-E10) applicable à partir de {@link #dateEffet}. */
@Entity
@Table(name = "prix_essence")
public class PrixEssence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date_effet", nullable = false, unique = true)
    private LocalDate dateEffet;

    @Column(name = "prix_litre", nullable = false)
    private double prixLitre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SourcePrix source = SourcePrix.MANUEL;

    public PrixEssence() {}

    public PrixEssence(LocalDate dateEffet, double prixLitre, SourcePrix source) {
        this.dateEffet = dateEffet;
        this.prixLitre = prixLitre;
        this.source = source;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getDateEffet() { return dateEffet; }
    public void setDateEffet(LocalDate dateEffet) { this.dateEffet = dateEffet; }
    public double getPrixLitre() { return prixLitre; }
    public void setPrixLitre(double prixLitre) { this.prixLitre = prixLitre; }
    public SourcePrix getSource() { return source; }
    public void setSource(SourcePrix source) { this.source = source; }
}
