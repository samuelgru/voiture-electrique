package fr.perso.zoe.electricite;

import fr.perso.zoe.electricite.TarifCreClient.TarifOfficiel;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TarifCreClientTest {

    // Extrait du fichier de la CRE (BOM en tête, virgule décimale, dernière ligne sans date de fin)
    private static final String CSV = "﻿DATE_DEBUT;DATE_FIN;P_SOUSCRITE;PART_FIXE_HT;PART_FIXE_TTC;PART_VARIABLE_HC_HT;PART_VARIABLE_HC_TTC;PART_VARIABLE_HP_HT;PART_VARIABLE_HP_TTC\r\n"
            + "01/08/2025;31/01/2026;6;140,4;186,6;0,1004;0,1635;0,1390;0,2081\r\n"
            + "01/02/2026;31/07/2026;6;141,6;188,24;0,1007;0,1578;0,1412;0,2065\r\n"
            + "01/02/2026;31/07/2026;9;176,16;235,92;0,1007;0,1578;0,1412;0,2065\r\n"
            + "01/08/2026;;6;143,28;190,81;0,1018;0,1589;0,1479;0,2142\r\n"
            + "01/08/2026;;9;178,8;239,83;0,1018;0,1589;0,1479;0,2142\r\n";

    @Test
    void prendLeDernierTarifEnVigueur() {
        assertThat(TarifCreClient.analyser(CSV, LocalDate.of(2026, 11, 29)))
                .contains(new TarifOfficiel(LocalDate.of(2026, 8, 1), 0.1589, 0.2142));
    }

    @Test
    void ignoreUnTarifPasEncoreEnVigueur() {
        assertThat(TarifCreClient.analyser(CSV, LocalDate.of(2026, 7, 31)))
                .contains(new TarifOfficiel(LocalDate.of(2026, 2, 1), 0.1578, 0.2065));
        assertThat(TarifCreClient.analyser(CSV, LocalDate.of(2025, 1, 1))).isEmpty();
    }

    @Test
    void ignoreUnFormatInattendu() {
        assertThat(TarifCreClient.analyser("A;B\n1;2\n", LocalDate.of(2026, 11, 29))).isEmpty();
        assertThat(TarifCreClient.analyser("", LocalDate.of(2026, 11, 29))).isEmpty();
    }

    @Test
    void ignoreDesPrixAberrants() {
        String csv = "DATE_DEBUT;PART_VARIABLE_HC_TTC;PART_VARIABLE_HP_TTC\n01/08/2026;15,89;0,2142\n01/02/2026;0,1578;0,2065\n";
        assertThat(TarifCreClient.analyser(csv, LocalDate.of(2026, 11, 29)))
                .contains(new TarifOfficiel(LocalDate.of(2026, 2, 1), 0.1578, 0.2065));
    }

    @Test
    void telechargeEtAnalyseLeFichier() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        serveur.expect(requestTo("http://localhost/hphc.csv"))
                .andRespond(withSuccess(CSV.getBytes(java.nio.charset.StandardCharsets.UTF_8), MediaType.parseMediaType("text/csv")));
        TarifCreClient client = new TarifCreClient(new ElectriciteProperties(true, "http://localhost/hphc.csv"), builder);

        assertThat(client.tarifEnVigueur(LocalDate.of(2026, 11, 29)))
                .contains(new TarifOfficiel(LocalDate.of(2026, 8, 1), 0.1589, 0.2142));
        serveur.verify();
    }
}
