package fr.perso.zoe.service;

import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.repository.VehiculeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VehiculeServiceTest {

    private final VehiculeRepository repository = mock(VehiculeRepository.class);
    private final VehiculeService service = new VehiculeService(repository);

    private static Vehicule parametres(Integer duree, Integer km, Double penalite) {
        Vehicule p = new Vehicule();
        p.setNom("Zoé");
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratDureeAns(duree);
        p.setContratKm(km);
        p.setPenaliteParKm(penalite);
        p.setKmDebut(16203);
        p.setConsoEssenceL100(4.5);
        return p;
    }

    private void refuse(Vehicule p, String message) {
        assertThatThrownBy(() -> service.enregistrer(p))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(message);
        verify(repository, never()).save(any());
    }

    @Test
    void accepteUnContratComplet() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.enregistrer(parametres(3, 30000, 0.0943)).isContratDefini()).isTrue();
    }

    @Test
    void accepteUnContratSansPenalite() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.enregistrer(parametres(3, 30000, null)).getPenaliteParKm()).isNull();
    }

    @Test
    void accepteAucunContrat() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.enregistrer(parametres(null, null, null)).isContratDefini()).isFalse();
    }

    @Test
    void refuseUnKilometrageSansDuree() {
        refuse(parametres(null, 30000, null), "à la fois le kilométrage et la durée");
    }

    @Test
    void refuseUneDureeSansKilometrage() {
        refuse(parametres(3, null, null), "à la fois le kilométrage et la durée");
    }

    @Test
    void refuseUnePenaliteSansContrat() {
        refuse(parametres(null, null, 0.0943), "pénalité");
    }

    @Test
    void refuseDesValeursIncoherentes() {
        refuse(parametres(0, 30000, null), "au moins 1 an");
        refuse(parametres(3, 0, null), "supérieur à 0");
        refuse(parametres(3, 30000, -0.1), "négative");
    }

    @Test
    void refuseUneDateDeDebutAbsente() {
        Vehicule p = parametres(null, null, null);
        p.setContratDebut(null);
        refuse(p, "date de début");
    }

    @Test
    void refuseUnNomAbsent() {
        Vehicule p = parametres(null, null, null);
        p.setNom("  ");
        refuse(p, "nom du véhicule");
    }

    @Test
    void normaliseLeVin() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        Vehicule p = parametres(null, null, null);
        p.setVin(" vf1rfb00123456789 ");
        assertThat(service.enregistrer(p).getVin()).isEqualTo("VF1RFB00123456789");
    }

    @Test
    void unVinVideDevientAbsent() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        Vehicule p = parametres(null, null, null);
        p.setVin("   ");
        assertThat(service.enregistrer(p).getVin()).isNull();
    }

    @Test
    void refuseUnVinMalForme() {
        Vehicule p = parametres(null, null, null);
        p.setVin("TROP-COURT");
        refuse(p, "17 caractères");
    }

    @Test
    void refuseUnVinDejaUtiliseParUnAutreVehicule() {
        Vehicule autre = parametres(null, null, null);
        autre.setId(2L);
        autre.setNom("Twingo");
        when(repository.findByVin("VF1RFB00123456789")).thenReturn(java.util.Optional.of(autre));
        Vehicule p = parametres(null, null, null);
        p.setId(1L);
        p.setVin("VF1RFB00123456789");
        refuse(p, "déjà utilisé par le véhicule « Twingo »");
    }

    @Test
    void accepteLeVinDuMemeVehicule() {
        when(repository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        Vehicule lui = parametres(null, null, null);
        lui.setId(1L);
        when(repository.findByVin("VF1RFB00123456789")).thenReturn(java.util.Optional.of(lui));
        Vehicule p = parametres(null, null, null);
        p.setId(1L);
        p.setVin("VF1RFB00123456789");
        assertThat(service.enregistrer(p).getVin()).isEqualTo("VF1RFB00123456789");
    }

    @Test
    void resoudreRetourneLeVehiculeDemandeOuLeVehiculeParDefaut() {
        Vehicule premier = parametres(null, null, null);
        premier.setId(1L);
        Vehicule second = parametres(null, null, null);
        second.setId(2L);
        when(repository.findFirstByOrderByIdAsc()).thenReturn(java.util.Optional.of(premier));
        when(repository.findById(2L)).thenReturn(java.util.Optional.of(second));
        when(repository.findById(9L)).thenReturn(java.util.Optional.empty());

        assertThat(service.resoudre(null)).isEqualTo(1L);
        assertThat(service.resoudre(2L)).isEqualTo(2L);
        assertThatThrownBy(() -> service.resoudre(9L)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void modifierUnVehiculeInconnuEstRefuse() {
        when(repository.findById(9L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.modifier(9L, parametres(null, null, null)))
                .isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).save(any());
    }
}
