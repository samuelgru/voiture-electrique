package fr.perso.zoe.essence;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PrixCarburantClientTest {

    private static final String URL = "http://localhost/records";
    private final EssenceProperties props = new EssenceProperties(true, "35", URL, 5);

    private PrixCarburantClient client(MockRestServiceServer[] serveur) {
        RestClient.Builder builder = RestClient.builder();
        serveur[0] = MockRestServiceServer.bindTo(builder).build();
        return new PrixCarburantClient(props, builder);
    }

    private static MockRestServiceServer repondre(PrixCarburantClient c, MockRestServiceServer s, String json) {
        s.expect(requestTo(org.hamcrest.Matchers.startsWith(URL)))
                .andExpect(queryParam("where", "code_departement%3D%2235%22%20and%20e10_prix%20is%20not%20null"))
                .andExpect(queryParam("limit", "1"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        return s;
    }

    @Test
    void lAnrondiLaMoyenneAuMillieme() {
        MockRestServiceServer[] s = new MockRestServiceServer[1];
        PrixCarburantClient c = client(s);
        repondre(c, s[0], "{\"total_count\":116,\"results\":[{\"prix\":1.884103448275862,\"nb\":116}]}");

        assertThat(c.prixMoyenE10()).contains(1.884);
        s[0].verify();
    }

    @Test
    void ignoreUneMoyenneSurTropPeuDeStations() {
        MockRestServiceServer[] s = new MockRestServiceServer[1];
        PrixCarburantClient c = client(s);
        repondre(c, s[0], "{\"results\":[{\"prix\":1.9,\"nb\":2}]}");

        assertThat(c.prixMoyenE10()).isEmpty();
    }

    @Test
    void ignoreUnePrixAberrant() {
        MockRestServiceServer[] s = new MockRestServiceServer[1];
        PrixCarburantClient c = client(s);
        repondre(c, s[0], "{\"results\":[{\"prix\":18.84,\"nb\":116}]}");

        assertThat(c.prixMoyenE10()).isEmpty();
    }

    @Test
    void ignoreUneReponseSansPrix() {
        MockRestServiceServer[] s = new MockRestServiceServer[1];
        PrixCarburantClient c = client(s);
        repondre(c, s[0], "{\"results\":[{\"prix\":null,\"nb\":0}]}");

        assertThat(c.prixMoyenE10()).isEmpty();
    }
}
