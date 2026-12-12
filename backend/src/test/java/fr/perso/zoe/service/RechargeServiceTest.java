package fr.perso.zoe.service;

import fr.perso.zoe.dto.RechargeRequest;
import fr.perso.zoe.model.Lieu;
import fr.perso.zoe.model.Recharge;
import fr.perso.zoe.repository.LieuPersoRepository;
import fr.perso.zoe.repository.RechargeRepository;
import fr.perso.zoe.repository.TarifRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RechargeServiceTest {

    private final RechargeRepository repository = mock(RechargeRepository.class);
    private final RechargeService service = new RechargeService(repository, mock(TarifRepository.class),
            mock(LieuPersoRepository.class), new CalculRechargeService());

    private static RechargeRequest requete(LocalDateTime debut, LocalDateTime fin) {
        return new RechargeRequest(Lieu.MAISON, null, debut, fin, null, null, 23.65, null);
    }

    @Test
    void refuseUneRechargeDeTrente_jours_faute_de_frappe_sur_le_mois() {
        // fin saisie le 30/12 au lieu du 30/11
        var req = requete(LocalDateTime.of(2026, 11, 29, 22, 30), LocalDateTime.of(2026, 12, 30, 6, 15));
        assertThatThrownBy(() -> service.creer(1L, req))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("plus de 48 h");
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUneFinAvantLeDebut() {
        var req = requete(LocalDateTime.of(2026, 11, 30, 6, 15), LocalDateTime.of(2026, 11, 29, 22, 30));
        assertThatThrownBy(() -> service.creer(1L, req)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void accepteUneRechargeDeNuit() {
        when(repository.save(any(Recharge.class))).thenAnswer(i -> i.getArgument(0));
        var req = requete(LocalDateTime.of(2026, 11, 29, 22, 30), LocalDateTime.of(2026, 11, 30, 6, 15));
        assertThat(service.creer(1L, req).kwh()).isEqualTo(23.65);
    }
}
