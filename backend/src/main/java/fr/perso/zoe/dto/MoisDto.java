package fr.perso.zoe.dto;

import java.time.LocalDate;

/** Une ligne du tableau mensuel de l'onglet "Synthèse". */
public record MoisDto(
        LocalDate mois,
        boolean enCours,
        /** Vrai pour un mois postérieur à la fin du contrat (véhicule conservé) : plus de forfait kilométrique. */
        boolean horsContrat,
        Integer kmDebut,
        Integer kmMensuel,
        /** Vide hors contrat, ou si aucun forfait kilométrique n'est défini. */
        Double resteAFaire,
        Double kmParJour,
        double kwh,
        double cout,
        int nbRecharges,
        Double prixEssence,
        Double coutEssence,
        Double gain
) {}
