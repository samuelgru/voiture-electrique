package fr.perso.zoe.service;

import fr.perso.zoe.model.Parametres;
import fr.perso.zoe.repository.ParametresRepository;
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

class ParametresServiceTest {

    private final ParametresRepository repository = mock(ParametresRepository.class);
    private final ParametresService service = new ParametresService(repository);

    private static Parametres parametres(Integer duree, Integer km, Double penalite) {
        Parametres p = new Parametres();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratDureeAns(duree);
        p.setContratKm(km);
        p.setPenaliteParKm(penalite);
        p.setKmDebut(16203);
        p.setConsoEssenceL100(4.5);
        return p;
    }

    private void refuse(Parametres p, String message) {
        assertThatThrownBy(() -> service.enregistrer(p))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(message);
        verify(repository, never()).save(any());
    }

    @Test
    void accepteUnContratComplet() {
        when(repository.save(any(Parametres.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.enregistrer(parametres(3, 30000, 0.0943)).isContratDefini()).isTrue();
    }

    @Test
    void accepteUnContratSansPenalite() {
        when(repository.save(any(Parametres.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.enregistrer(parametres(3, 30000, null)).getPenaliteParKm()).isNull();
    }

    @Test
    void accepteAucunContrat() {
        when(repository.save(any(Parametres.class))).thenAnswer(i -> i.getArgument(0));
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
        Parametres p = parametres(null, null, null);
        p.setContratDebut(null);
        refuse(p, "date de début");
    }
}
