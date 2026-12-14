package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static dev.eriksonwilliam.fraudguard.domain.Papel.ANALISTA;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * O limite de taxa por HTTP real, com rajada de 3 e reposição de 1 por minuto:
 * nenhuma ficha volta durante o teste, então o resultado não depende do tempo.
 * A conta exata do balde é testada com relógio controlado em {@code LimitarTaxaTest}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "fraudguard.seguranca.limite-de-taxa.capacidade=3",
        "fraudguard.seguranca.limite-de-taxa.reposicao-por-minuto=1"})
class LimiteDeTaxaHttpTest {

    @LocalServerPort
    private int porta;

    @Test
    void passarDoLimiteE429ComRetryAfterEAntesDaAutenticacao() {
        ClienteHttp cliente = new ClienteHttp(porta);
        for (int vez = 0; vez < 3; vez++) {
            assertThat(cliente.get("/casos", ANALISTA).statusCode()).isEqualTo(200);
        }

        HttpResponse<String> comCredencial = cliente.get("/casos", ANALISTA);
        HttpResponse<String> semCredencial = cliente.comAutorizacao("GET", "/casos", "", null);

        for (HttpResponse<String> barrada : java.util.List.of(comCredencial, semCredencial)) {
            cliente.assertProblema(barrada, 429, null);
            long espera = Long.parseLong(barrada.headers().firstValue("Retry-After").orElseThrow());
            assertThat(espera).isBetween(1L, 60L);
        }
        assertThat(cliente.comAutorizacao("GET", "/actuator/health/readiness", "", null).statusCode()).isEqualTo(200);
    }
}
