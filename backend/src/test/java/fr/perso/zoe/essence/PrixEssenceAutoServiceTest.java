package fr.perso.zoe.essence;

import fr.perso.zoe.model.PrixEssence;
import fr.perso.zoe.model.SourcePrix;
import fr.perso.zoe.repository.PrixEssenceRepository;
import fr.perso.zoe.service.SynchroService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PrixEssenceAutoServiceTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    // 17 décembre 2026 : le prix doit être daté du 1er décembre
    private final Clock horloge = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), PARIS);
    private final PrixEssenceRepository repository = mock(PrixEssenceRepository.class);
    private final PrixCarburantClient client = mock(PrixCarburantClient.class);
    private final SynchroService synchro = mock(SynchroService.class);
    private final EssenceProperties props = new EssenceProperties(true, "35", "http://x", 5);

    private PrixEssenceAutoService service(EssenceProperties p) {
        return new PrixEssenceAutoService(repository, client, p, synchro, horloge);
    }

    @Test
    void enregistreLePrixDuMoisDateDuPremier() {
        when(repository.existsByDateEffet(LocalDate.of(2026, 12, 1))).thenReturn(false);
        when(client.prixMoyenE10()).thenReturn(Optional.of(1.884));

        assertThat(service(props).releverMoisCourant()).isTrue();

        ArgumentCaptor<PrixEssence> c = ArgumentCaptor.forClass(PrixEssence.class);
        verify(repository).save(c.capture());
        assertThat(c.getValue().getDateEffet()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(c.getValue().getPrixLitre()).isEqualTo(1.884);
        assertThat(c.getValue().getSource()).isEqualTo(SourcePrix.AUTO);
    }

    @Test
    void neFaitRienSiLeMoisADejaUnPrix() {
        when(repository.existsByDateEffet(LocalDate.of(2026, 12, 1))).thenReturn(true);

        assertThat(service(props).releverMoisCourant()).isFalse();

        verifyNoInteractions(client);
        verify(repository, never()).save(any());
    }

    @Test
    void neFaitRienSiDesactive() {
        assertThat(service(new EssenceProperties(false, "35", "http://x", 5)).releverMoisCourant()).isFalse();
        verifyNoInteractions(repository, client);
    }

    @Test
    void rienEnregistreSiLApiNeDonnePasDePrix() {
        when(client.prixMoyenE10()).thenReturn(Optional.empty());

        assertThat(service(props).releverMoisCourant()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void uneErreurReseauNeSePropagePas() {
        when(client.prixMoyenE10()).thenThrow(new IllegalStateException("API indisponible"));

        assertThat(service(props).releverMoisCourant()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void unPrixSaisiEntreTempsNEstJamaisEcrase() {
        when(client.prixMoyenE10()).thenReturn(Optional.of(1.9));
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("doublon"));

        assertThat(service(props).releverMoisCourant()).isFalse();
    }
}
