package fr.perso.zoe.service;

import fr.perso.zoe.dto.MoisDto;
import fr.perso.zoe.dto.SyntheseDto;
import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.model.ReleveKm;
import fr.perso.zoe.repository.PrixEssenceRepository;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.repository.TarifRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SyntheseServiceTest {

    private final VehiculeService vehiculeService = mock(VehiculeService.class);
    private final RechargeService rechargeService = mock(RechargeService.class);
    private final TarifRepository tarifRepository = mock(TarifRepository.class);
    private final PrixEssenceRepository prixEssenceRepository = mock(PrixEssenceRepository.class);
    private final ReleveKmRepository releveRepository = mock(ReleveKmRepository.class);
    private final SyntheseService service = new SyntheseService(vehiculeService, rechargeService, tarifRepository,
            prixEssenceRepository, releveRepository, new CalculRechargeService(), "Europe/Paris");

    private static Vehicule vehicule(LocalDate debut, Integer duree, Integer km, Double penalite) {
        Vehicule p = new Vehicule();
        p.setId(1L);
        p.setNom("Zoé");
        p.setContratDebut(debut);
        p.setContratDureeAns(duree);
        p.setContratKm(km);
        p.setKmDebut(0);
        p.setPenaliteParKm(penalite);
        p.setConsoEssenceL100(5);
        return p;
    }

    /** Un relevé le 1er de chaque mois depuis {@code debut}, à kmParMois kilomètres par mois. */
    private void relevesMensuels(LocalDate debut, LocalDate jusqua, int kmParMois) {
        List<ReleveKm> releves = new ArrayList<>();
        int i = 0;
        for (LocalDate d = debut; !d.isAfter(jusqua); d = d.plusMonths(1), i++) {
            releves.add(new ReleveKm(1L, d, i * kmParMois));
        }
        when(releveRepository.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(releves);
    }

    private void donnees(Vehicule p, LocalDate premierReleve, LocalDate dernierReleve, int kmParMois) {
        when(vehiculeService.get(1L)).thenReturn(p);
        when(rechargeService.lister(1L)).thenReturn(List.of());
        when(tarifRepository.findAllByOrderByDateEffetAsc()).thenReturn(List.of());
        when(prixEssenceRepository.findAllByOrderByDateEffetAsc()).thenReturn(List.of());
        relevesMensuels(premierReleve, dernierReleve, kmParMois);
    }

    @Test
    void contratEnCours_calculeEcartPenaliteEtProjection() {
        // 12 000 km sur 1 an = 1 000 km/mois ; 1 500 km parcourus par mois
        donnees(vehicule(LocalDate.of(2026, 1, 1), 1, 12000, 0.1), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 1), 1500);

        SyntheseDto s = service.calculer(1L, LocalDate.of(2026, 4, 15));

        assertThat(s.contratDefini()).isTrue();
        assertThat(s.contratTermine()).isFalse();
        assertThat(s.contratFin()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(s.mois()).hasSize(4).noneMatch(MoisDto::horsContrat);
        assertThat(s.mois().get(0).resteAFaire()).isCloseTo(-500, within(1e-9));
        // 3 mois clos x 500 km en trop
        assertThat(s.ecartContratMoisPrecedent()).isCloseTo(1500, within(1e-9));
        assertThat(s.penalite()).isCloseTo(150, within(1e-9));
        assertThat(s.kmProjetesFinContrat()).isNotNull();
    }

    @Test
    void sansContrat_suiviKilometriqueEtCoutsSeulement() {
        donnees(vehicule(LocalDate.of(2026, 1, 1), null, null, null), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 1), 1500);

        SyntheseDto s = service.calculer(1L, LocalDate.of(2026, 4, 15));

        assertThat(s.contratDefini()).isFalse();
        assertThat(s.contratTermine()).isFalse();
        assertThat(s.contratDebut()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(s.contratFin()).isNull();
        assertThat(s.kmParMois()).isNull();
        assertThat(s.ecartContratMois()).isNull();
        assertThat(s.ecartContratMoisPrecedent()).isNull();
        assertThat(s.penalite()).isNull();
        assertThat(s.kmProjetesFinContrat()).isNull();
        assertThat(s.mois()).hasSize(4);
        assertThat(s.mois()).allSatisfy(m -> {
            assertThat(m.horsContrat()).isFalse();
            assertThat(m.resteAFaire()).isNull();
        });
        assertThat(s.mois().get(0).kmMensuel()).isEqualTo(1500);
        assertThat(s.mois().get(0).kmParJour()).isCloseTo(1500 / 31.0, within(1e-9));
        assertThat(s.kmParcourus()).isEqualTo(4500);
    }

    @Test
    void contratSansPenalite_ecartCalculeMaisPasDeMontant() {
        donnees(vehicule(LocalDate.of(2026, 1, 1), 1, 12000, null), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 1), 1500);

        SyntheseDto s = service.calculer(1L, LocalDate.of(2026, 4, 15));

        assertThat(s.ecartContratMoisPrecedent()).isCloseTo(1500, within(1e-9));
        assertThat(s.penaliteParKm()).isNull();
        assertThat(s.penalite()).isNull();
    }

    @Test
    void contratTermine_leSuiviContinueEtLEcartResteFige() {
        // contrat de 1 an (12 000 km) terminé fin 2023 ; le véhicule est conservé et suivi jusqu'en mars 2026
        var debut = LocalDate.of(2023, 1, 1);
        donnees(vehicule(debut, 1, 12000, 0.1), debut, LocalDate.of(2026, 3, 1), 1500);

        SyntheseDto s = service.calculer(1L, LocalDate.of(2026, 3, 15));

        assertThat(s.contratTermine()).isTrue();
        assertThat(s.kmProjetesFinContrat()).isNull();
        assertThat(s.ecartProjeteFinContrat()).isNull();
        assertThat(s.mois()).hasSize(39); // janvier 2023 -> mars 2026
        assertThat(s.mois().stream().filter(MoisDto::horsContrat)).hasSize(27);
        assertThat(s.mois().get(11).horsContrat()).isFalse();  // décembre 2023
        assertThat(s.mois().get(12).horsContrat()).isTrue();   // janvier 2024
        // hors contrat : plus de forfait, mais les kilomètres restent suivis
        assertThat(s.mois().get(12).resteAFaire()).isNull();
        assertThat(s.mois().get(12).kmMensuel()).isEqualTo(1500);
        // bilan figé du contrat : 12 mois x 500 km en trop
        assertThat(s.ecartContratMoisPrecedent()).isCloseTo(6000, within(1e-9));
        assertThat(s.ecartContratMois()).isCloseTo(6000, within(1e-9));
        assertThat(s.penalite()).isCloseTo(600, within(1e-9));
        // les totaux couvrent toute la vie du véhicule
        assertThat(s.kmParcourus()).isEqualTo(38 * 1500);
    }

    @Test
    void contratTermine_ecartIdentiqueQuelleQueSoitLaDateDuJour() {
        var debut = LocalDate.of(2023, 1, 1);
        donnees(vehicule(debut, 1, 12000, 0.1), debut, LocalDate.of(2026, 3, 1), 1500);

        SyntheseDto enJanvier2024 = service.calculer(1L, LocalDate.of(2024, 1, 15));
        SyntheseDto enMars2026 = service.calculer(1L, LocalDate.of(2026, 3, 15));

        assertThat(enJanvier2024.ecartContratMoisPrecedent()).isEqualTo(enMars2026.ecartContratMoisPrecedent());
        assertThat(enJanvier2024.penalite()).isEqualTo(enMars2026.penalite());
    }
}
