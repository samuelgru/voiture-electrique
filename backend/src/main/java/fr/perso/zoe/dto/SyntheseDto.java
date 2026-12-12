package fr.perso.zoe.dto;

import java.time.LocalDate;
import java.util.List;

public record SyntheseDto(
        // Suivi / contrat : seuls le début et le kilométrage de départ sont toujours connus.
        LocalDate contratDebut,
        /** Vrai si le forfait kilométrique (kilométrage du contrat et durée) est renseigné. */
        boolean contratDefini,
        /** Vrai quand la date du jour est postérieure à la fin du contrat : le véhicule est conservé. */
        boolean contratTermine,
        LocalDate contratFin,
        Integer contratDureeAns,
        Integer contratKm,
        Double kmParAn,
        Double kmParMois,
        Double kmParJour,
        // Kilométrage
        int kmDebut,
        Integer kmActuel,
        LocalDate dateKmActuel,
        Integer kmParcourus,
        int nbMois,
        Double ecartContratMoisPrecedent,
        Double ecartContratMois,
        Double penaliteParKm,
        Double penalite,
        Double kmProjetesFinContrat,
        Double ecartProjeteFinContrat,
        // Consommation électrique
        double kwhTotal,
        double coutElectricite,
        Double coutAu100km,
        Double kwhAu100km,
        // Comparaison essence
        double consoEssenceL100,
        Double prixLitreEssence,
        Double prixEssenceAu100km,
        double coutEssence,
        double gainTotal,
        Double gainParMois,
        List<MoisDto> mois
) {}
