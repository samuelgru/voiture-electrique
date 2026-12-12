package fr.perso.zoe.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Vue d'ensemble de tous les véhicules : une ligne par véhicule, un total, et le coût mensuel d'électricité par véhicule.
 * Chaque véhicule est compté depuis son propre début de suivi (pas de période commune).
 */
public record ConsolidationDto(List<Ligne> vehicules, Total total, List<LocalDate> mois, List<Serie> series) {

    /** Les chiffres d'un véhicule ; l'écart au contrat et la pénalité ne sont jamais additionnés entre véhicules. */
    public record Ligne(
            Long vehiculeId,
            String nom,
            LocalDate debutSuivi,
            Integer kmParcourus,
            double kwh,
            double coutElectricite,
            Double coutAu100km,
            double coutEssence,
            double gain,
            boolean contratDefini,
            boolean contratTermine,
            /** Km en trop (positif) ou en moins sur les mois clos du contrat ; vide sans contrat. */
            Double ecartContrat,
            Double penalite
    ) {}

    /**
     * @param coutAu100km coût d'électricité des véhicules ayant des kilomètres ÷ leurs kilomètres × 100
     *                    (recalculé sur les totaux, pas une moyenne de moyennes)
     */
    public record Total(int kmParcourus, double kwh, double coutElectricite, Double coutAu100km, double coutEssence, double gain) {}

    /** Coût d'électricité de chaque mois de {@code mois} (même ordre) ; 0 avant le début du suivi du véhicule. */
    public record Serie(Long vehiculeId, String nom, List<Double> couts) {}
}
