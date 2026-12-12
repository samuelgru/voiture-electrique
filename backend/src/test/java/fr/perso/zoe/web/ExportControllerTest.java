package fr.perso.zoe.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExportControllerTest {

    @Test
    void nomDeFichierSansAccentsNiEspaces() {
        assertThat(ExportController.nomDeFichier("Zoé")).isEqualTo("zoe");
        assertThat(ExportController.nomDeFichier("Dacia Spring")).isEqualTo("dacia-spring");
        assertThat(ExportController.nomDeFichier("  Twingo E-Tech / 2 ")).isEqualTo("twingo-e-tech-2");
    }

    @Test
    void nomDeFichierParDefaut() {
        assertThat(ExportController.nomDeFichier("???")).isEqualTo("zoe");
        assertThat(ExportController.nomDeFichier(null)).isEqualTo("zoe");
    }
}
