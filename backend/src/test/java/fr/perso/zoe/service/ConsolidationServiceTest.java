package fr.perso.zoe.service;

import fr.perso.zoe.dto.ConsolidationDto;
import fr.perso.zoe.dto.MoisDto;
import fr.perso.zoe.dto.SyntheseDto;
import fr.perso.zoe.model.Vehicule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConsolidationServiceTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 15);

    private final VehiculeService vehicules = mock(VehiculeService.class);
    private final SyntheseService syntheses = mock(SyntheseService.class);
    private final ConsolidationService service = new ConsolidationService(vehicules, syntheses, "Europe/Paris");

    private static Vehicule vehicule(long id, String nom) {
        Vehicule v = new Vehicule();
        v.setId(id);
        v.setNom(nom);
        return v;
    }

    private static MoisDto mois(LocalDate m, double cout) {
        return new MoisDto(m, false, false, null, null, null, null, 0, cout, 0, null, null, null);
    }

    private static SyntheseDto synthese(LocalDate debut, boolean contratDefini, Integer km, double kwh, double cout,
                                        Double coutAu100, double essence, double gain, Double ecart, Double penalite,
                                        List<MoisDto> mois) {
        return new SyntheseDto(debut, contratDefini, false, null, null, null, null, null, null, 0, null, null, km, 0,
                ecart, ecart, null, penalite, null, null, kwh, cout, coutAu100, null, 5, null, null, essence, gain, null, mois);
    }

    private void donnees(Vehicule v, SyntheseDto s) {
        when(syntheses.calculer(eq(v.getId()), any())).thenReturn(s);
    }

    @Test
    void additionneLesVehiculesEtRecalculeLeCoutAu100SurLesTotaux() {
        var zoe = vehicule(1, "Zoé");
        var spring = vehicule(2, "Spring");
        when(vehicules.lister()).thenReturn(List.of(zoe, spring));
        donnees(zoe, synthese(LocalDate.of(2026, 10, 1), true, 1000, 200, 40, 4.0, 150, 110, 50.0, 4.7,
                List.of(mois(LocalDate.of(2026, 10, 1), 15), mois(LocalDate.of(2026, 11, 1), 15), mois(LocalDate.of(2026, 12, 1), 10))));
        donnees(spring, synthese(LocalDate.of(2026, 11, 1), false, 500, 80, 30, 6.0, 60, 30, null, null,
                List.of(mois(LocalDate.of(2026, 11, 1), 20), mois(LocalDate.of(2026, 12, 1), 10))));

        ConsolidationDto c = service.calculer(AUJOURDHUI);

        assertThat(c.vehicules()).hasSize(2);
        assertThat(c.total().kmParcourus()).isEqualTo(1500);
        assertThat(c.total().kwh()).isCloseTo(280, within(1e-9));
        assertThat(c.total().coutElectricite()).isCloseTo(70, within(1e-9));
        assertThat(c.total().coutEssence()).isCloseTo(210, within(1e-9));
        assertThat(c.total().gain()).isCloseTo(140, within(1e-9));
        // 70 € pour 1 500 km = 4,67 €/100 km (et non la moyenne de 4,0 et 6,0)
        assertThat(c.total().coutAu100km()).isCloseTo(70.0 / 1500 * 100, within(1e-9));
    }

    @Test
    void lEcartEtLaPenaliteRestentDansLaLigneDeChaqueVehicule() {
        var zoe = vehicule(1, "Zoé");
        var spring = vehicule(2, "Spring");
        when(vehicules.lister()).thenReturn(List.of(zoe, spring));
        donnees(zoe, synthese(LocalDate.of(2026, 10, 1), true, 1000, 200, 40, 4.0, 150, 110, 50.0, 4.7, List.of()));
        donnees(spring, synthese(LocalDate.of(2026, 11, 1), false, 500, 80, 30, 6.0, 60, 30, null, null, List.of()));

        ConsolidationDto c = service.calculer(AUJOURDHUI);

        assertThat(c.vehicules().get(0).ecartContrat()).isEqualTo(50.0);
        assertThat(c.vehicules().get(0).penalite()).isEqualTo(4.7);
        assertThat(c.vehicules().get(1).contratDefini()).isFalse();
        assertThat(c.vehicules().get(1).ecartContrat()).isNull();
        assertThat(c.vehicules().get(1).penalite()).isNull();
    }

    @Test
    void alignesLesCoutsMensuelsSurUnAxeCommun() {
        var zoe = vehicule(1, "Zoé");
        var spring = vehicule(2, "Spring");
        when(vehicules.lister()).thenReturn(List.of(zoe, spring));
        donnees(zoe, synthese(LocalDate.of(2026, 10, 1), true, 1000, 200, 40, 4.0, 150, 110, 0.0, null,
                List.of(mois(LocalDate.of(2026, 10, 1), 15), mois(LocalDate.of(2026, 11, 1), 15), mois(LocalDate.of(2026, 12, 1), 10))));
        donnees(spring, synthese(LocalDate.of(2026, 11, 1), false, 500, 80, 30, 6.0, 60, 30, null, null,
                List.of(mois(LocalDate.of(2026, 11, 1), 20), mois(LocalDate.of(2026, 12, 1), 10))));

        ConsolidationDto c = service.calculer(AUJOURDHUI);

        assertThat(c.mois()).containsExactly(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));
        assertThat(c.series().get(0).couts()).containsExactly(15.0, 15.0, 10.0);
        // le second véhicule n'existait pas encore en octobre : 0
        assertThat(c.series().get(1).couts()).containsExactly(0.0, 20.0, 10.0);
    }

    @Test
    void unVehiculeSansKilometresNeFausseniLeRatioNiLeTotalDesKm() {
        var zoe = vehicule(1, "Zoé");
        var neuf = vehicule(2, "Neuf");
        when(vehicules.lister()).thenReturn(List.of(zoe, neuf));
        donnees(zoe, synthese(LocalDate.of(2026, 10, 1), false, 1000, 200, 40, 4.0, 150, 110, null, null, List.of()));
        // des recharges (12 €) mais aucun relevé du compteur
        donnees(neuf, synthese(LocalDate.of(2026, 12, 1), false, null, 30, 12, null, 0, -12, null, null, List.of()));

        ConsolidationDto c = service.calculer(AUJOURDHUI);

        assertThat(c.total().kmParcourus()).isEqualTo(1000);
        assertThat(c.total().coutElectricite()).isCloseTo(52, within(1e-9));      // le coût total compte tout
        assertThat(c.total().coutAu100km()).isCloseTo(4.0, within(1e-9));          // le ratio, seulement les km connus
        assertThat(c.vehicules().get(1).kmParcourus()).isNull();
    }

    @Test
    void sansVehiculeLaConsolidationEstVide() {
        when(vehicules.lister()).thenReturn(List.of());

        ConsolidationDto c = service.calculer(AUJOURDHUI);

        assertThat(c.vehicules()).isEmpty();
        assertThat(c.mois()).isEmpty();
        assertThat(c.total().kmParcourus()).isZero();
        assertThat(c.total().coutAu100km()).isNull();
    }
}
