package fr.perso.zoe.service;

import fr.perso.zoe.dto.ImportResultDto;
import fr.perso.zoe.dto.RechargeDto;
import fr.perso.zoe.model.*;
import fr.perso.zoe.repository.LieuPersoRepository;
import fr.perso.zoe.repository.PrixEssenceRepository;
import fr.perso.zoe.repository.RechargeRepository;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.repository.TarifRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Un fichier exporté doit pouvoir être réimporté sans perte. */
class ExportImportExcelTest {

    private static Tarif tarif(LocalDate date, double hc, double hp, LocalTime debutHc, LocalTime finHc) {
        Tarif t = new Tarif();
        t.setDateEffet(date);
        t.setPrixHc(hc);
        t.setPrixHp(hp);
        t.setHeureDebutHc(debutHc);
        t.setHeureFinHc(finHc);
        return t;
    }

    private static RechargeDto dto(Lieu lieu, LocalDateTime debut, LocalDateTime fin, Double pctDebut, Double pctFin,
                                   double kwh, String commentaire) {
        return new RechargeDto(null, lieu, null, lieu == Lieu.AUTRE ? "Borne du travail" : null, debut, fin, pctDebut, pctFin, kwh, commentaire,
                pctDebut != null && pctFin != null ? pctFin - pctDebut : null, 11.2, 8, 3.2, 1.5, 1.97, 1.0, 2.97);
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportPuisImportRestitueLesDonnees() throws Exception {
        Vehicule p = new Vehicule();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratDureeAns(3);
        p.setContratKm(30000);
        p.setKmDebut(16203);
        p.setPenaliteParKm(0.0943);
        p.setConsoEssenceL100(4.5);

        List<Tarif> tarifs = List.of(
                tarif(LocalDate.of(2025, 9, 1), 0.1635, 0.2081, LocalTime.of(22, 0), LocalTime.of(6, 0)),
                tarif(LocalDate.of(2026, 2, 1), 0.1579, 0.2065, LocalTime.of(23, 0), LocalTime.of(6, 20)));
        List<PrixEssence> essence = List.of(
                new PrixEssence(LocalDate.of(2025, 9, 1), 1.85, SourcePrix.MANUEL),
                new PrixEssence(LocalDate.of(2026, 2, 1), 1.912, SourcePrix.AUTO));
        List<RechargeDto> recharges = List.of(
                dto(Lieu.MAISON, LocalDateTime.of(2025, 9, 5, 21, 37), LocalDateTime.of(2025, 9, 6, 8, 49), 0.67, 1.0, 16.85, "Première recharge"),
                dto(Lieu.AUTRE, LocalDateTime.of(2026, 3, 5, 12, 0), LocalDateTime.of(2026, 3, 5, 14, 0), null, null, 10, null));
        LieuPerso travail = new LieuPerso();
        travail.setNom("Borne du travail");
        travail.setPrixKwh(0.42);
        List<ReleveKm> releves = List.of(
                new ReleveKm(1L, LocalDate.of(2025, 9, 1), 16203),
                new ReleveKm(1L, LocalDate.of(2025, 10, 1), 17517),
                new ReleveKm(1L, LocalDate.of(2026, 3, 15), 28396));

        byte[] fichier = ExportExcelService.ecrire(p, recharges, tarifs, releves, List.of(travail), essence);

        RechargeRepository rechargeRepo = mock(RechargeRepository.class);
        TarifRepository tarifRepo = mock(TarifRepository.class);
        ReleveKmRepository releveRepo = mock(ReleveKmRepository.class);
        LieuPersoRepository lieuRepo = mock(LieuPersoRepository.class);
        PrixEssenceRepository essenceRepo = mock(PrixEssenceRepository.class);
        VehiculeService vehiculeService = mock(VehiculeService.class);
        Vehicule cible = new Vehicule();
        org.mockito.Mockito.when(vehiculeService.get(1L)).thenReturn(cible);

        ImportResultDto resultat = new ImportExcelService(rechargeRepo, tarifRepo, releveRepo, lieuRepo, essenceRepo, vehiculeService, "Europe/Paris")
                .importer(1L, new ByteArrayInputStream(fichier));

        assertThat(resultat.recharges()).isEqualTo(2);
        assertThat(resultat.tarifs()).isEqualTo(2);
        assertThat(resultat.releves()).isEqualTo(3);
        assertThat(resultat.avertissements()).isEmpty();

        assertThat(cible.getContratDebut()).isEqualTo(p.getContratDebut());
        assertThat(cible.getContratDureeAns()).isEqualTo(3);
        assertThat(cible.getContratKm()).isEqualTo(30000);
        assertThat(cible.getKmDebut()).isEqualTo(16203);
        assertThat(cible.getPenaliteParKm()).isCloseTo(0.0943, within(1e-9));
        assertThat(cible.getConsoEssenceL100()).isCloseTo(4.5, within(1e-9));

        ArgumentCaptor<List<Recharge>> rc = ArgumentCaptor.forClass(List.class);
        verify(rechargeRepo).saveAll(rc.capture());
        List<Recharge> lues = rc.getValue();
        assertThat(lues).hasSize(2);
        assertThat(lues.get(0).getLieu()).isEqualTo(Lieu.MAISON);
        assertThat(lues.get(0).getDebut()).isEqualTo(LocalDateTime.of(2025, 9, 5, 21, 37));
        assertThat(lues.get(0).getFin()).isEqualTo(LocalDateTime.of(2025, 9, 6, 8, 49));
        assertThat(lues.get(0).getPctDebut()).isCloseTo(0.67, within(1e-9));
        assertThat(lues.get(0).getPctFin()).isCloseTo(1.0, within(1e-9));
        assertThat(lues.get(0).getKwh()).isCloseTo(16.85, within(1e-9));
        assertThat(lues.get(0).getCommentaire()).isEqualTo("Première recharge");
        assertThat(lues.get(1).getLieu()).isEqualTo(Lieu.AUTRE);
        assertThat(lues.get(1).getPctDebut()).isNull();
        assertThat(lues.get(1).getCommentaire()).isNull();
        assertThat(lues.get(1).getLieuPerso().getNom()).isEqualTo("Borne du travail");
        assertThat(lues.get(1).getLieuPerso().getPrixKwh()).isCloseTo(0.42, within(1e-9));

        ArgumentCaptor<Iterable<Tarif>> tc = ArgumentCaptor.forClass(Iterable.class);
        verify(tarifRepo).saveAll(tc.capture());
        List<Tarif> tarifsLus = List.copyOf((java.util.Collection<Tarif>) tc.getValue());
        assertThat(tarifsLus).hasSize(2);
        assertThat(tarifsLus.get(1).getDateEffet()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(tarifsLus.get(1).getPrixHc()).isCloseTo(0.1579, within(1e-9));
        assertThat(tarifsLus.get(1).getPrixHp()).isCloseTo(0.2065, within(1e-9));
        assertThat(tarifsLus.get(0).getHeureDebutHc()).isEqualTo(LocalTime.of(22, 0));
        assertThat(tarifsLus.get(1).getHeureDebutHc()).isEqualTo(LocalTime.of(23, 0));
        assertThat(tarifsLus.get(1).getHeureFinHc()).isEqualTo(LocalTime.of(6, 20));

        ArgumentCaptor<Iterable<PrixEssence>> pc = ArgumentCaptor.forClass(Iterable.class);
        verify(essenceRepo).saveAll(pc.capture());
        List<PrixEssence> essenceLus = List.copyOf((java.util.Collection<PrixEssence>) pc.getValue());
        assertThat(essenceLus).extracting(PrixEssence::getDateEffet)
                .containsExactly(LocalDate.of(2025, 9, 1), LocalDate.of(2026, 2, 1));
        assertThat(essenceLus.get(0).getPrixLitre()).isCloseTo(1.85, within(1e-9));
        assertThat(essenceLus.get(1).getPrixLitre()).isCloseTo(1.912, within(1e-9));
        verify(essenceRepo).deleteAllInBatch();

        ArgumentCaptor<Iterable<ReleveKm>> kc = ArgumentCaptor.forClass(Iterable.class);
        verify(releveRepo).saveAll(kc.capture());
        List<ReleveKm> relevesLus = List.copyOf((java.util.Collection<ReleveKm>) kc.getValue());
        // le dernier relevé n'est pas dupliqué à la date du jour
        assertThat(relevesLus).extracting(ReleveKm::getDateReleve)
                .containsExactly(LocalDate.of(2025, 9, 1), LocalDate.of(2025, 10, 1), LocalDate.of(2026, 3, 15));
        assertThat(relevesLus).extracting(ReleveKm::getKilometrage).containsExactly(16203, 17517, 28396);
    }

    /** Ancien classeur : pas d'onglet « Prix Essence », le prix du litre est dans la colonne E de « Prix Electricité ». */
    @Test
    @SuppressWarnings("unchecked")
    void ancienClasseurLitLePrixEssenceDansLaColonneE() throws Exception {
        Vehicule p = new Vehicule();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratDureeAns(3);
        p.setContratKm(30000);
        p.setKmDebut(16203);
        byte[] fichier = ExportExcelService.ecrire(p,
                List.of(dto(Lieu.MAISON, LocalDateTime.of(2025, 9, 5, 21, 37), LocalDateTime.of(2025, 9, 6, 8, 49), null, null, 10, null)),
                List.of(tarif(LocalDate.of(2025, 9, 1), 0.1635, 0.2081, LocalTime.of(22, 0), LocalTime.of(6, 0))),
                List.of(new ReleveKm(1L, LocalDate.of(2025, 9, 1), 16203)), List.of(), List.of());
        byte[] ancien;
        try (org.apache.poi.ss.usermodel.Workbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new ByteArrayInputStream(fichier));
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            wb.removeSheetAt(wb.getSheetIndex("Prix Essence"));
            wb.getSheet("Prix Electricité").getRow(2).createCell(4).setCellValue(1.77);
            wb.write(out);
            ancien = out.toByteArray();
        }

        PrixEssenceRepository essenceRepo = mock(PrixEssenceRepository.class);
        VehiculeService vehiculeService = mock(VehiculeService.class);
        org.mockito.Mockito.when(vehiculeService.get(1L)).thenReturn(new Vehicule());
        new ImportExcelService(mock(RechargeRepository.class), mock(TarifRepository.class), mock(ReleveKmRepository.class),
                mock(LieuPersoRepository.class), essenceRepo, vehiculeService, "Europe/Paris")
                .importer(1L, new ByteArrayInputStream(ancien));

        ArgumentCaptor<Iterable<PrixEssence>> pc = ArgumentCaptor.forClass(Iterable.class);
        verify(essenceRepo).saveAll(pc.capture());
        List<PrixEssence> lus = List.copyOf((java.util.Collection<PrixEssence>) pc.getValue());
        assertThat(lus).hasSize(1);
        assertThat(lus.get(0).getDateEffet()).isEqualTo(LocalDate.of(2025, 9, 1));
        assertThat(lus.get(0).getPrixLitre()).isCloseTo(1.77, within(1e-9));
    }

    /** Véhicule sans contrat : l'export laisse les cellules vides et l'import remet le contrat à vide. */
    @Test
    void sansContratLExportPuisLImportRemetLeContratAVide() throws Exception {
        Vehicule p = new Vehicule();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setKmDebut(16203);
        p.setConsoEssenceL100(4.5);
        byte[] fichier = ExportExcelService.ecrire(p, List.of(), List.of(),
                List.of(new ReleveKm(1L, LocalDate.of(2025, 9, 1), 16203)), List.of(), List.of());

        // la cible avait un contrat : l'import doit l'effacer au lieu de conserver l'ancien
        Vehicule cible = new Vehicule();
        cible.setContratDureeAns(3);
        cible.setContratKm(30000);
        cible.setPenaliteParKm(0.0943);
        ImportResultDto resultat = importer(fichier, cible);

        assertThat(cible.getContratDureeAns()).isNull();
        assertThat(cible.getContratKm()).isNull();
        assertThat(cible.getPenaliteParKm()).isNull();
        assertThat(cible.isContratDefini()).isFalse();
        assertThat(cible.getKmDebut()).isEqualTo(16203);
        assertThat(resultat.avertissements()).noneMatch(a -> a.contains("Contrat"));
    }

    @Test
    void contratSansPenaliteRestitueLaPenaliteVide() throws Exception {
        Vehicule p = new Vehicule();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratDureeAns(3);
        p.setContratKm(30000);
        p.setKmDebut(16203);
        p.setConsoEssenceL100(4.5);
        byte[] fichier = ExportExcelService.ecrire(p, List.of(), List.of(),
                List.of(new ReleveKm(1L, LocalDate.of(2025, 9, 1), 16203)), List.of(), List.of());

        Vehicule cible = new Vehicule();
        cible.setPenaliteParKm(0.0943);
        importer(fichier, cible);

        assertThat(cible.isContratDefini()).isTrue();
        assertThat(cible.getPenaliteParKm()).isNull();
    }

    @Test
    void contratPartielDansLeFichierEstIgnoreAvecUnAvertissement() throws Exception {
        Vehicule p = new Vehicule();
        p.setContratDebut(LocalDate.of(2025, 9, 1));
        p.setContratKm(30000); // durée absente
        p.setKmDebut(16203);
        p.setConsoEssenceL100(4.5);
        byte[] fichier = ExportExcelService.ecrire(p, List.of(), List.of(),
                List.of(new ReleveKm(1L, LocalDate.of(2025, 9, 1), 16203)), List.of(), List.of());

        Vehicule cible = new Vehicule();
        ImportResultDto resultat = importer(fichier, cible);

        assertThat(cible.isContratDefini()).isFalse();
        assertThat(cible.getContratKm()).isNull();
        assertThat(resultat.avertissements()).anyMatch(a -> a.contains("Contrat incomplet"));
    }

    private static ImportResultDto importer(byte[] fichier, Vehicule cible) throws Exception {
        VehiculeService vehiculeService = mock(VehiculeService.class);
        org.mockito.Mockito.when(vehiculeService.get(1L)).thenReturn(cible);
        return new ImportExcelService(mock(RechargeRepository.class), mock(TarifRepository.class),
                mock(ReleveKmRepository.class), mock(LieuPersoRepository.class), mock(PrixEssenceRepository.class),
                vehiculeService, "Europe/Paris").importer(1L, new ByteArrayInputStream(fichier));
    }

    // ---------------------------------------------------------------- plusieurs véhicules

    private static Vehicule vehicule(long id, String nom) {
        Vehicule v = new Vehicule();
        v.setId(id);
        v.setNom(nom);
        v.setContratDebut(LocalDate.of(2025, 9, 1));
        v.setKmDebut(0);
        v.setConsoEssenceL100(5);
        return v;
    }

    /** Fichier d'un véhicule avec une recharge au lieu « Borne du travail », un tarif, un prix de l'essence et un relevé. */
    private static byte[] fichierAvecDonneesCommunes() throws Exception {
        LieuPerso travail = new LieuPerso();
        travail.setNom("Borne du travail");
        travail.setPrixKwh(0.42);
        return ExportExcelService.ecrire(vehicule(2, "Spring"),
                List.of(dto(Lieu.AUTRE, LocalDateTime.of(2026, 3, 5, 12, 0), LocalDateTime.of(2026, 3, 5, 14, 0), null, null, 10, null)),
                List.of(tarif(LocalDate.of(2025, 9, 1), 0.1635, 0.2081, LocalTime.of(22, 0), LocalTime.of(6, 0)),
                        tarif(LocalDate.of(2026, 2, 1), 0.1579, 0.2065, LocalTime.of(22, 0), LocalTime.of(6, 0))),
                List.of(new ReleveKm(2L, LocalDate.of(2025, 9, 1), 100)), List.of(travail),
                List.of(new PrixEssence(LocalDate.of(2025, 9, 1), 1.85, SourcePrix.MANUEL),
                        new PrixEssence(LocalDate.of(2026, 2, 1), 1.912, SourcePrix.MANUEL)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void avecPlusieursVehiculesLesDonneesCommunesSontCompleteesSansRemplacerLExistant() throws Exception {
        RechargeRepository rechargeRepo = mock(RechargeRepository.class);
        TarifRepository tarifRepo = mock(TarifRepository.class);
        ReleveKmRepository releveRepo = mock(ReleveKmRepository.class);
        LieuPersoRepository lieuRepo = mock(LieuPersoRepository.class);
        PrixEssenceRepository essenceRepo = mock(PrixEssenceRepository.class);
        VehiculeService vehiculeService = mock(VehiculeService.class);
        org.mockito.Mockito.when(vehiculeService.lister()).thenReturn(List.of(vehicule(1, "Zoé"), vehicule(2, "Spring")));
        org.mockito.Mockito.when(vehiculeService.get(2L)).thenReturn(vehicule(2, "Spring"));
        // déjà en base : le lieu (à un autre prix), le tarif du 01/09/2025 (à un autre prix) et le prix de l'essence du 01/09/2025
        LieuPerso lieuExistant = new LieuPerso();
        lieuExistant.setNom("Borne du travail");
        lieuExistant.setPrixKwh(0.30);
        org.mockito.Mockito.when(lieuRepo.findAll()).thenReturn(List.of(lieuExistant));
        Tarif tarifExistant = tarif(LocalDate.of(2025, 9, 1), 0.20, 0.25, LocalTime.of(22, 0), LocalTime.of(6, 0));
        org.mockito.Mockito.when(tarifRepo.findAll()).thenReturn(List.of(tarifExistant));
        org.mockito.Mockito.when(essenceRepo.findAll()).thenReturn(List.of(new PrixEssence(LocalDate.of(2025, 9, 1), 1.85, SourcePrix.AUTO)));

        ImportResultDto resultat = new ImportExcelService(rechargeRepo, tarifRepo, releveRepo, lieuRepo, essenceRepo, vehiculeService, "Europe/Paris")
                .importer(2L, new ByteArrayInputStream(fichierAvecDonneesCommunes()));

        // jamais de remplacement des données communes
        verify(tarifRepo, org.mockito.Mockito.never()).deleteAllInBatch();
        verify(lieuRepo, org.mockito.Mockito.never()).deleteAllInBatch();
        verify(essenceRepo, org.mockito.Mockito.never()).deleteAllInBatch();
        // les données du véhicule 2 seulement
        verify(rechargeRepo).supprimerDuVehicule(2L);
        verify(releveRepo).supprimerDuVehicule(2L);

        ArgumentCaptor<Iterable<Tarif>> tc = ArgumentCaptor.forClass(Iterable.class);
        verify(tarifRepo).saveAll(tc.capture());
        assertThat(List.copyOf((java.util.Collection<Tarif>) tc.getValue())).extracting(Tarif::getDateEffet)
                .containsExactly(LocalDate.of(2026, 2, 1));           // seul le tarif manquant est ajouté
        assertThat(resultat.tarifs()).isEqualTo(1);
        ArgumentCaptor<Iterable<PrixEssence>> pc = ArgumentCaptor.forClass(Iterable.class);
        verify(essenceRepo).saveAll(pc.capture());
        assertThat(List.copyOf((java.util.Collection<PrixEssence>) pc.getValue())).extracting(PrixEssence::getDateEffet)
                .containsExactly(LocalDate.of(2026, 2, 1));
        ArgumentCaptor<Iterable<LieuPerso>> lc = ArgumentCaptor.forClass(Iterable.class);
        verify(lieuRepo).saveAll(lc.capture());
        assertThat(lc.getValue()).isEmpty();                              // le lieu existe déjà : rien à créer

        // la recharge importée est rattachée au lieu existant, pas à un doublon
        ArgumentCaptor<List<Recharge>> rc = ArgumentCaptor.forClass(List.class);
        verify(rechargeRepo).saveAll(rc.capture());
        assertThat(rc.getValue()).hasSize(1);
        assertThat(rc.getValue().get(0).getVehiculeId()).isEqualTo(2L);
        assertThat(rc.getValue().get(0).getLieuPerso()).isSameAs(lieuExistant);

        assertThat(resultat.avertissements()).anyMatch(a -> a.contains("Plusieurs véhicules"));
        assertThat(resultat.avertissements()).anyMatch(a -> a.contains("Borne du travail") && a.contains("ignoré"));
        assertThat(resultat.avertissements()).anyMatch(a -> a.contains("tarif(s) du fichier existent déjà"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void avecPlusieursVehiculesUnNouveauLieuEstCree() throws Exception {
        RechargeRepository rechargeRepo = mock(RechargeRepository.class);
        LieuPersoRepository lieuRepo = mock(LieuPersoRepository.class);
        VehiculeService vehiculeService = mock(VehiculeService.class);
        org.mockito.Mockito.when(vehiculeService.lister()).thenReturn(List.of(vehicule(1, "Zoé"), vehicule(2, "Spring")));
        org.mockito.Mockito.when(vehiculeService.get(2L)).thenReturn(vehicule(2, "Spring"));
        org.mockito.Mockito.when(lieuRepo.findAll()).thenReturn(List.of());

        new ImportExcelService(rechargeRepo, mock(TarifRepository.class), mock(ReleveKmRepository.class), lieuRepo,
                mock(PrixEssenceRepository.class), vehiculeService, "Europe/Paris")
                .importer(2L, new ByteArrayInputStream(fichierAvecDonneesCommunes()));

        ArgumentCaptor<Iterable<LieuPerso>> lc = ArgumentCaptor.forClass(Iterable.class);
        verify(lieuRepo).saveAll(lc.capture());
        assertThat(lc.getValue()).extracting(LieuPerso::getNom).containsExactly("Borne du travail");
    }
}
