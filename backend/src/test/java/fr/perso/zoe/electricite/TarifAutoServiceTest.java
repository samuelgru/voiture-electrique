package fr.perso.zoe.electricite;

import fr.perso.zoe.electricite.TarifCreClient.TarifOfficiel;
import fr.perso.zoe.model.SourcePrix;
import fr.perso.zoe.model.Tarif;
import fr.perso.zoe.repository.TarifRepository;
import fr.perso.zoe.service.SynchroService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TarifAutoServiceTest {

    private final Clock horloge = Clock.fixed(Instant.parse("2026-11-29T08:00:00Z"), ZoneId.of("Europe/Paris"));
    private final TarifRepository repository = mock(TarifRepository.class);
    private final TarifCreClient client = mock(TarifCreClient.class);
    private final SynchroService synchro = mock(SynchroService.class);
    private final ElectriciteProperties props = new ElectriciteProperties(true, "http://x");
    private final TarifAutoService service = new TarifAutoService(repository, client, props, synchro, horloge);
    private final TarifOfficiel officiel = new TarifOfficiel(LocalDate.of(2026, 8, 1), 0.1589, 0.2142);

    private static Tarif tarif(LocalDate date, LocalTime debutHc, LocalTime finHc) {
        Tarif t = new Tarif();
        t.setDateEffet(date);
        t.setPrixHc(0.15);
        t.setPrixHp(0.2);
        t.setHeureDebutHc(debutHc);
        t.setHeureFinHc(finHc);
        return t;
    }

    @Test
    void creeLeNouveauTarifEnReprenantLesHeuresCreuses() {
        when(repository.findAllByOrderByDateEffetAsc()).thenReturn(List.of(
                tarif(LocalDate.of(2025, 9, 1), LocalTime.of(22, 0), LocalTime.of(6, 0)),
                tarif(LocalDate.of(2026, 2, 1), LocalTime.of(23, 0), LocalTime.of(6, 20))));
        when(client.tarifEnVigueur(LocalDate.of(2026, 11, 29))).thenReturn(Optional.of(officiel));

        assertThat(service.releverTarif()).isTrue();

        ArgumentCaptor<Tarif> c = ArgumentCaptor.forClass(Tarif.class);
        verify(repository).save(c.capture());
        Tarif t = c.getValue();
        assertThat(t.getDateEffet()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(t.getPrixHc()).isEqualTo(0.1589);
        assertThat(t.getPrixHp()).isEqualTo(0.2142);
        assertThat(t.getHeureDebutHc()).isEqualTo(LocalTime.of(23, 0));
        assertThat(t.getHeureFinHc()).isEqualTo(LocalTime.of(6, 20));
        assertThat(t.getSource()).isEqualTo(SourcePrix.AUTO);
    }

    @Test
    void neFaitRienSiLeTarifExisteDeja() {
        when(repository.findAllByOrderByDateEffetAsc()).thenReturn(List.of(
                tarif(LocalDate.of(2026, 8, 1), LocalTime.of(22, 0), LocalTime.of(6, 0))));
        when(client.tarifEnVigueur(any())).thenReturn(Optional.of(officiel));

        assertThat(service.releverTarif()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void neReintroduitJamaisUnTarifPlusAncienQueLeDernierConnu() {
        // tarif saisi à la main au 1er octobre : le tarif officiel du 1er août ne doit pas être ajouté
        when(repository.findAllByOrderByDateEffetAsc()).thenReturn(List.of(
                tarif(LocalDate.of(2026, 10, 1), LocalTime.of(22, 0), LocalTime.of(6, 0))));
        when(client.tarifEnVigueur(any())).thenReturn(Optional.of(officiel));

        assertThat(service.releverTarif()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void heuresCreusesParDefautSansTarifExistant() {
        when(repository.findAllByOrderByDateEffetAsc()).thenReturn(List.of());
        when(client.tarifEnVigueur(any())).thenReturn(Optional.of(officiel));

        assertThat(service.releverTarif()).isTrue();
        ArgumentCaptor<Tarif> c = ArgumentCaptor.forClass(Tarif.class);
        verify(repository).save(c.capture());
        assertThat(c.getValue().getHeureDebutHc()).isEqualTo(LocalTime.of(22, 0));
        assertThat(c.getValue().getHeureFinHc()).isEqualTo(LocalTime.of(6, 0));
    }

    @Test
    void desactiveOuEnErreurNeFaitRien() {
        assertThat(new TarifAutoService(repository, client, new ElectriciteProperties(false, "x"), synchro, horloge).releverTarif()).isFalse();
        verifyNoInteractions(client);

        when(client.tarifEnVigueur(any())).thenThrow(new IllegalStateException("CRE indisponible"));
        assertThat(service.releverTarif()).isFalse();
        verify(repository, never()).save(any());
    }
}
