package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static dev.eriksonwilliam.fraudguard.domain.Papel.ADMIN;
import static dev.eriksonwilliam.fraudguard.domain.Papel.ANALISTA;
import static dev.eriksonwilliam.fraudguard.domain.Papel.REVISOR;
import static dev.eriksonwilliam.fraudguard.infrastructure.http.ApiHttpTest.transacao;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.CredenciaisDeTeste;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Os cenários críticos (aprovar, revisar com escalada, conter) por HTTP real,
 * acompanhados só pelo que a operação enxerga (ADR-006): as métricas em
 * {@code /actuator/metrics}, só para ADMIN, e o log estruturado com o id de
 * correlação. Nenhuma justificativa nem senha aparece no log.
 *
 * <p>Contexto novo, para que os contadores comecem do zero.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@ExtendWith(OutputCaptureExtension.class)
class ObservabilidadeHttpTest {

    private static final String APROVACAO = "{\"justificativa\":\"segredo-da-aprovacao\"}";
    private static final String ESCALADA = "{\"justificativa\":\"segredo-da-escalada\"}";
    private static final String RECUSA = "{\"justificativa\":\"segredo-da-recusa\"}";
    private static final String CONTENCAO = "{\"justificativa\":\"segredo-da-contencao\"}";
    private static final String REVERSAO = "{\"justificativa\":\"segredo-da-reversao\"}";

    @LocalServerPort
    private int porta;

    private ClienteHttp cliente;

    @BeforeEach
    void conectar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void aprovarRevisarEConterFicamVisiveisEmMetricasELogSemTextoLivre(CapturedOutput saida) {
        HttpResponse<String> avaliacao = cliente.enviar(cliente.requisicao("/avaliacoes", ANALISTA)
                .header("X-Request-Id", "jornada-obs-01")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(transacao("tx-obs-1", "650000", "BR")))
                .build());
        assertThat(avaliacao.statusCode()).isEqualTo(201);
        assertThat(avaliacao.headers().firstValue("X-Request-Id")).hasValue("jornada-obs-01");

        // Aprovar.
        cliente.corpo(cliente.post("/casos/caso-tx-obs-1/aprovacao", APROVACAO, REVISOR));
        // Revisar com escalada: o revisor escala, não pode concluir, o admin recusa.
        cliente.corpo(cliente.post("/avaliacoes", transacao("tx-obs-2", "conta-exemplo-02", "650000", "BR"), ANALISTA));
        cliente.corpo(cliente.post("/casos/caso-tx-obs-2/escalada", ESCALADA, REVISOR));
        assertThat(cliente.post("/casos/caso-tx-obs-2/aprovacao", APROVACAO, REVISOR).statusCode()).isEqualTo(403);
        cliente.corpo(cliente.post("/casos/caso-tx-obs-2/recusa", RECUSA, ADMIN));
        // Conter e reverter.
        cliente.corpo(cliente.post("/contas/conta-exemplo-03/contencao", CONTENCAO, ADMIN));
        cliente.corpo(cliente.post("/contas/conta-exemplo-03/contencao/reversao", REVERSAO, ADMIN));
        // Recusas na borda.
        assertThat(cliente.post("/contas/conta-exemplo-03/contencao", CONTENCAO, ANALISTA).statusCode()).isEqualTo(403);
        HttpResponse<String> semCredencial = cliente.comAutorizacao("GET", "/actuator/metrics", "", null);
        cliente.assertProblema(semCredencial, 401, null);
        assertThat(semCredencial.headers().firstValue("X-Request-Id")).isPresent();
        cliente.assertProblema(cliente.get("/actuator/metrics", REVISOR), 403, null);

        assertThat(contagem("fraudguard.decisoes", "faixa:MEDIO")).isEqualTo(2);
        assertThat(contagem("fraudguard.avaliacao.duracao")).isEqualTo(2);
        assertThat(contagem("fraudguard.casos.abertos", "faixa:MEDIO")).isEqualTo(2);
        assertThat(contagem("fraudguard.casos.revisoes", "estado:APROVADO")).isEqualTo(1);
        assertThat(contagem("fraudguard.casos.revisoes", "estado:ESCALADO")).isEqualTo(1);
        assertThat(contagem("fraudguard.casos.revisoes", "estado:RECUSADO")).isEqualTo(1);
        assertThat(contagem("fraudguard.contencoes", "acao:APLICAR")).isEqualTo(1);
        assertThat(contagem("fraudguard.contencoes", "acao:REVERTER")).isEqualTo(1);
        assertThat(contagem("fraudguard.requisicoes.recusadas", "motivo:SEM_PERMISSAO")).isEqualTo(3);
        assertThat(contagem("fraudguard.requisicoes.recusadas", "motivo:NAO_AUTENTICADO")).isEqualTo(1);

        List<String> eventos = Arrays.stream(saida.getOut().split("\\R")).filter(linha -> linha.contains("\"evento\"")).toList();
        assertThat(eventos).filteredOn(linha -> linha.contains("\"evento\":\"transacao_avaliada\""))
                .anySatisfy(linha -> assertThat(linha).contains("\"requestId\":\"jornada-obs-01\"", "\"transacaoId\":\"tx-obs-1\""));
        assertThat(eventos).filteredOn(linha -> linha.contains("\"evento\":\"caso_revisado\"")).hasSize(3);
        assertThat(eventos).filteredOn(linha -> linha.contains("\"evento\":\"contencao_alterada\"")).hasSize(2);
        assertThat(eventos).filteredOn(linha -> linha.contains("\"evento\":\"requisicao_recusada\"")).hasSize(4);
        assertThat(saida.getAll()).doesNotContain("segredo-da-", "650000", "Authorization");
        for (Papel papel : Papel.values()) {
            assertThat(saida.getAll()).doesNotContain(CredenciaisDeTeste.senha(papel));
        }
    }

    private double contagem(String metrica, String... etiquetas) {
        StringBuilder caminho = new StringBuilder("/actuator/metrics/").append(metrica);
        for (int i = 0; i < etiquetas.length; i++) {
            caminho.append(i == 0 ? "?" : "&").append("tag=").append(etiquetas[i]);
        }
        HttpResponse<String> resposta = cliente.get(caminho.toString(), ADMIN);
        return cliente.corpo(resposta).get("measurements").get(0).get("value").asDouble();
    }
}
