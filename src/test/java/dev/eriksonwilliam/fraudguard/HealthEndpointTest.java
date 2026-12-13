package dev.eriksonwilliam.fraudguard;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Sobe a aplicação inteira numa porta real e fala HTTP com ela, como um
 * orquestrador faria: liveness e readiness respondem UP e nada além do health
 * fica exposto no actuator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HealthEndpointTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int porta;

    @Test
    void livenessRespondeUp() throws Exception {
        HttpResponse<String> resposta = get("/actuator/health/liveness");

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).isEqualTo("{\"status\":\"UP\"}");
    }

    @Test
    void readinessRespondeUp() throws Exception {
        HttpResponse<String> resposta = get("/actuator/health/readiness");

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).isEqualTo("{\"status\":\"UP\"}");
    }

    @Test
    void healthNaoExpoeDetalhesNemComponentes() throws Exception {
        HttpResponse<String> resposta = get("/actuator/health");

        // Os nomes dos grupos de probe aparecem; componentes e detalhes, não.
        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).isEqualTo("{\"groups\":[\"liveness\",\"readiness\"],\"status\":\"UP\"}");
    }

    @Test
    void endpointsSensiveisDoActuatorNaoFicamExpostos() throws Exception {
        for (String caminho : new String[] {"/actuator/env", "/actuator/beans", "/actuator/configprops", "/actuator/metrics"}) {
            assertThat(get(caminho).statusCode()).as(caminho).isEqualTo(404);
        }
    }

    private HttpResponse<String> get(String caminho) throws IOException, InterruptedException {
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + caminho)).GET().build();
        return http.send(requisicao, HttpResponse.BodyHandlers.ofString());
    }
}
