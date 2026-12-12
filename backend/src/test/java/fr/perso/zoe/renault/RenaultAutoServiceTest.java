package fr.perso.zoe.renault;

import fr.perso.zoe.model.Lieu;
import fr.perso.zoe.model.Recharge;
import fr.perso.zoe.model.ReleveKm;
import fr.perso.zoe.renault.RenaultClient.ChargeRenault;
import fr.perso.zoe.repository.RechargeRepository;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.service.SynchroService;
import fr.perso.zoe.service.VehiculeService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RenaultAutoServiceTest {

    private final RenaultClient client = mock(RenaultClient.class);
    private final RechargeRepository recharges = mock(RechargeRepository.class);
    private final ReleveKmRepository releves = mock(ReleveKmRepository.class);
    private final VehiculeService vehicules = mock(VehiculeService.class);
    private final SynchroService synchro = mock(SynchroService.class);
    private final RenaultProperties props = new RenaultProperties(true, "http://x", 30);

    private RenaultAutoService service(String instant) {
        Vehicule zoe = new Vehicule();
        zoe.setId(1L);
        when(vehicules.parDefaut()).thenReturn(zoe);
        return new RenaultAutoService(client, props, recharges, releves, vehicules, synchro,
                Clock.fixed(Instant.parse(instant), ZoneId.of("Europe/Paris")));
    }

    @Test
    void enregistreLeKilometrageDu1er() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 11, 1), 28000)));
        when(client.kilometrage()).thenReturn(28677.4);

        assertThat(service("2026-12-01T05:15:00Z").releverKilometrage()).isTrue();

        ArgumentCaptor<ReleveKm> c = ArgumentCaptor.forClass(ReleveKm.class);
        verify(releves).save(c.capture());
        assertThat(c.getValue().getDateReleve()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(c.getValue().getKilometrage()).isEqualTo(28677);
    }

    @Test
    void neFaitRienSiLeReleveDu1erExiste() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 12, 1), 28600)));

        assertThat(service("2026-12-02T05:15:00Z").releverKilometrage()).isFalse();
        verify(client, never()).kilometrage();
    }

    @Test
    void neReleveRienApresLesPremiersJoursDuMois() {
        assertThat(service("2026-12-15T05:15:00Z").releverKilometrage()).isFalse();
        verifyNoInteractions(client);
    }

    @Test
    void releveHebdomadaireDateDuJour() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 12, 1), 28677)));
        when(client.kilometrage()).thenReturn(28810.0);

        assertThat(service("2026-12-13T05:30:00Z").releverKilometrageHebdo()).isTrue();

        ArgumentCaptor<ReleveKm> c = ArgumentCaptor.forClass(ReleveKm.class);
        verify(releves).save(c.capture());
        assertThat(c.getValue().getDateReleve()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(c.getValue().getKilometrage()).isEqualTo(28810);
    }

    @Test
    void releveHebdomadaireNeCreePasLeDebutDeMois() {
        // aucun relevé en décembre : le dimanche deviendrait à tort le « début de mois »
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 11, 1), 28000)));

        assertThat(service("2026-12-13T05:30:00Z").releverKilometrageHebdo()).isFalse();
        verify(client, never()).kilometrage();
        verify(releves, never()).save(any());
    }

    @Test
    void releveHebdomadaireNeFaitRienSiDejaReleveAujourdhui() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 11, 1), 28000)));

        assertThat(service("2026-11-01T05:30:00Z").releverKilometrageHebdo()).isFalse();
        verify(client, never()).kilometrage();
    }

    @Test
    void releveHebdomadaireIgnoreUnKilometrageInferieur() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 12, 1), 28677)));
        when(client.kilometrage()).thenReturn(28000.0);

        assertThat(service("2026-12-13T05:30:00Z").releverKilometrageHebdo()).isFalse();
        verify(releves, never()).save(any());
    }

    @Test
    void ignoreUnKilometrageInferieurAuDernierReleve() {
        when(releves.findAllByVehiculeIdOrderByDateReleveAsc(1L)).thenReturn(List.of(new ReleveKm(1L, LocalDate.of(2026, 11, 1), 29000)));
        when(client.kilometrage()).thenReturn(28677.0);

        assertThat(service("2026-12-01T05:15:00Z").releverKilometrage()).isFalse();
        verify(releves, never()).save(any());
    }

    @Test
    void convertitLesRechargesEnHeureLocaleEtLesAjouteDansLOrdre() {
        when(client.recharges(30)).thenReturn(List.of(
                new ChargeRenault(Instant.parse("2026-11-29T21:31:32Z"), Instant.parse("2026-11-30T05:16:48Z"), 23.65, 34.0, 85.0),
                new ChargeRenault(Instant.parse("2026-11-21T17:20:57Z"), Instant.parse("2026-11-22T07:53:49Z"), 42.2, 20.0, 100.0)));
        when(recharges.existsByVehiculeIdAndDebutLessThanEqualAndFinGreaterThanEqual(eq(1L), any(), any())).thenReturn(false);

        assertThat(service("2026-12-01T05:15:00Z").importerRecharges()).isEqualTo(2);

        ArgumentCaptor<Recharge> c = ArgumentCaptor.forClass(Recharge.class);
        verify(recharges, times(2)).save(c.capture());
        Recharge premiere = c.getAllValues().get(0);
        assertThat(premiere.getDebut()).isEqualTo(LocalDateTime.of(2026, 11, 21, 18, 20, 57));
        assertThat(premiere.getFin()).isEqualTo(LocalDateTime.of(2026, 11, 22, 8, 53, 49));
        assertThat(premiere.getKwh()).isEqualTo(42.2);
        assertThat(premiere.getPctDebut()).isEqualTo(0.2);
        assertThat(premiere.getPctFin()).isEqualTo(1.0);
        assertThat(premiere.getLieu()).isEqualTo(Lieu.MAISON);
    }

    @Test
    void neDoublePasUneRechargeDejaPresente() {
        when(client.recharges(30)).thenReturn(List.of(
                new ChargeRenault(Instant.parse("2026-11-29T21:31:32Z"), Instant.parse("2026-11-30T05:16:48Z"), 23.65, 34.0, 85.0)));
        when(recharges.existsByVehiculeIdAndDebutLessThanEqualAndFinGreaterThanEqual(1L,
                LocalDateTime.of(2026, 11, 30, 6, 16, 48), LocalDateTime.of(2026, 11, 29, 22, 31, 32))).thenReturn(true);

        assertThat(service("2026-12-01T05:15:00Z").importerRecharges()).isZero();
        verify(recharges, never()).save(any());
    }

    @Test
    void ignoreLesRechargesSansEnergie() {
        when(client.recharges(30)).thenReturn(List.of(
                new ChargeRenault(Instant.parse("2026-11-29T21:31:32Z"), Instant.parse("2026-11-30T05:16:48Z"), null, null, null),
                new ChargeRenault(Instant.parse("2026-11-29T21:31:32Z"), Instant.parse("2026-11-30T05:16:48Z"), 0.0, null, null)));

        assertThat(service("2026-12-01T05:15:00Z").importerRecharges()).isZero();
        verify(recharges, never()).save(any());
    }

    @Test
    void inactifNeFaitRien() {
        RenaultAutoService s = new RenaultAutoService(client, new RenaultProperties(false, "http://x", 30),
                recharges, releves, vehicules, synchro, Clock.systemUTC());
        assertThat(s.releverKilometrage()).isFalse();
        assertThat(s.importerRecharges()).isZero();
        verifyNoInteractions(client);
    }

    @Test
    void uneErreurDuSidecarNeLeveRien() {
        when(client.recharges(30)).thenThrow(new RuntimeException("sidecar arrêté"));
        assertThat(service("2026-12-01T05:15:00Z").importerRecharges()).isZero();
    }
}
