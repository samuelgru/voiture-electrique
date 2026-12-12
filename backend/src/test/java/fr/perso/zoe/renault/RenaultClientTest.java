package fr.perso.zoe.renault;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RenaultClientTest {

    private final RenaultProperties props = new RenaultProperties(true, "http://sidecar:8000", 30);
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
    private final RenaultClient client = new RenaultClient(props, builder);

    @Test
    void litLeKilometrage() {
        serveur.expect(requestTo("http://sidecar:8000/mileage?vin=VF1AAAAA111111111"))
                .andRespond(withSuccess("{\"km\":28677.0}", MediaType.APPLICATION_JSON));

        assertThat(client.kilometrage("VF1AAAAA111111111")).isEqualTo(28677.0);
        serveur.verify();
    }

    @Test
    void litLesRechargesAuFormatDuSidecar() {
        serveur.expect(requestTo("http://sidecar:8000/charges?vin=VF1AAAAA111111111&days=30"))
                .andRespond(withSuccess("{\"charges\":[{\"start\":\"2026-11-29T21:31:32Z\","
                        + "\"end\":\"2026-11-30T05:16:48Z\",\"kwh\":23.65,\"start_level\":34,\"end_level\":85,\"power\":null}]}", MediaType.APPLICATION_JSON));

        var recharges = client.recharges("VF1AAAAA111111111", 30);

        assertThat(recharges).hasSize(1);
        assertThat(recharges.get(0).start()).isEqualTo(Instant.parse("2026-11-29T21:31:32Z"));
        assertThat(recharges.get(0).kwh()).isEqualTo(23.65);
        assertThat(recharges.get(0).niveauDebut()).isEqualTo(34.0);
        assertThat(recharges.get(0).niveauFin()).isEqualTo(85.0);
        serveur.verify();
    }

    @Test
    void litLesVehiculesDuCompte() {
        serveur.expect(requestTo("http://sidecar:8000/vehicles"))
                .andRespond(withSuccess("{\"vehicles\":[{\"vin\":\"VF1AAAAA111111111\",\"brand\":\"RENAULT\",\"model\":\"ZOE\"},"
                        + "{\"vin\":\"VF1BBBBB222222222\",\"brand\":null,\"model\":null}]}", MediaType.APPLICATION_JSON));

        var vehicules = client.vehicules();

        assertThat(vehicules).hasSize(2);
        assertThat(vehicules.get(0).vin()).isEqualTo("VF1AAAAA111111111");
        assertThat(vehicules.get(0).brand()).isEqualTo("RENAULT");
        assertThat(vehicules.get(1).model()).isNull();
        serveur.verify();
    }
}
