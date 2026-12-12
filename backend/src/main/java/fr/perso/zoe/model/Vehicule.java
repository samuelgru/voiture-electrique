package fr.perso.zoe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;

/** Un véhicule suivi : son identité, son contrat (facultatif) et ses réglages de comparaison avec l'essence. */
@Entity
@Table(name = "vehicule")
public class Vehicule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    /** Numéro de série (17 caractères) : sert à retrouver le véhicule dans le compte MyRenault. Facultatif. */
    @Column(length = 17, unique = true)
    private String vin;

    @Column(name = "contrat_debut", nullable = false)
    private LocalDate contratDebut;

    /** Durée du contrat en années ; vide si le véhicule n'est pas sous contrat (achat, par exemple). */
    @Column(name = "contrat_duree_ans")
    private Integer contratDureeAns;

    /** Kilométrage total autorisé par le contrat ; vide si pas de forfait kilométrique. */
    @Column(name = "contrat_km")
    private Integer contratKm;

    @Column(name = "km_debut", nullable = false)
    private int kmDebut;

    /** Pénalité par kilomètre en trop ; vide si aucune pénalité n'est prévue. */
    @Column(name = "penalite_par_km")
    private Double penaliteParKm;

    @Column(name = "conso_essence_l100", nullable = false)
    private double consoEssenceL100;

    /** Vrai si le forfait kilométrique est connu : kilométrage du contrat et durée renseignés. */
    @JsonIgnore
    public boolean isContratDefini() {
        return contratKm != null && contratDureeAns != null;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getVin() { return vin; }
    public void setVin(String vin) { this.vin = vin; }
    public LocalDate getContratDebut() { return contratDebut; }
    public void setContratDebut(LocalDate contratDebut) { this.contratDebut = contratDebut; }
    public Integer getContratDureeAns() { return contratDureeAns; }
    public void setContratDureeAns(Integer contratDureeAns) { this.contratDureeAns = contratDureeAns; }
    public Integer getContratKm() { return contratKm; }
    public void setContratKm(Integer contratKm) { this.contratKm = contratKm; }
    public int getKmDebut() { return kmDebut; }
    public void setKmDebut(int kmDebut) { this.kmDebut = kmDebut; }
    public Double getPenaliteParKm() { return penaliteParKm; }
    public void setPenaliteParKm(Double penaliteParKm) { this.penaliteParKm = penaliteParKm; }
    public double getConsoEssenceL100() { return consoEssenceL100; }
    public void setConsoEssenceL100(double consoEssenceL100) { this.consoEssenceL100 = consoEssenceL100; }
}
