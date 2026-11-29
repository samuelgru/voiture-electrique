package fr.perso.zoe.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

/** Prix de l'électricité (HC/HP) et plage d'heures creuses applicables à partir de {@link #dateEffet}. */
@Entity
@Table(name = "tarif")
public class Tarif {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date_effet", nullable = false, unique = true)
    private LocalDate dateEffet;

    @Column(name = "prix_hc", nullable = false)
    private double prixHc;

    @Column(name = "prix_hp", nullable = false)
    private double prixHp;

    @Column(name = "heure_debut_hc", nullable = false)
    private LocalTime heureDebutHc = LocalTime.of(22, 0);

    @Column(name = "heure_fin_hc", nullable = false)
    private LocalTime heureFinHc = LocalTime.of(6, 0);

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SourcePrix source = SourcePrix.MANUEL;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getDateEffet() { return dateEffet; }
    public void setDateEffet(LocalDate dateEffet) { this.dateEffet = dateEffet; }
    public double getPrixHc() { return prixHc; }
    public void setPrixHc(double prixHc) { this.prixHc = prixHc; }
    public double getPrixHp() { return prixHp; }
    public void setPrixHp(double prixHp) { this.prixHp = prixHp; }
    public LocalTime getHeureDebutHc() { return heureDebutHc; }
    public void setHeureDebutHc(LocalTime heureDebutHc) { this.heureDebutHc = heureDebutHc; }
    public SourcePrix getSource() { return source; }
    public void setSource(SourcePrix source) { this.source = source; }
    public LocalTime getHeureFinHc() { return heureFinHc; }
    public void setHeureFinHc(LocalTime heureFinHc) { this.heureFinHc = heureFinHc; }
}
