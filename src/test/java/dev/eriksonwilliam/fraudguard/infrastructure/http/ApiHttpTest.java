package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static dev.eriksonwilliam.fraudguard.domain.Papel.ADMIN;
import static dev.eriksonwilliam.fraudguard.domain.Papel.ANALISTA;
import static dev.eriksonwilliam.fraudguard.domain.Papel.REVISOR;
import static dev.eriksonwilliam.fraudguard.infrastructure.http.ClienteHttp.valores;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;

/**
 * A API de negócio por HTTP real, numa porta aleatória e com credenciais: o
 * fluxo dos casos de demonstração, cada status de erro em ProblemDetail e o
 * contrato em /docs. A matriz de papéis e a contenção ficam em
 * {@link SegurancaHttpTest}.
 *
 * <p>Histórico, decisões e casos ficam em memória no contexto Spring; cada
 * método recebe um contexto novo para não herdar o estado do outro.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ApiHttpTest {

    static final String JUSTIFICADO = "{\"justificativa\":\"conferido\"}";

    @LocalServerPort
    private int porta;

    @Autowired
    private HistoricoDeTransacoes historico;

    private ClienteHttp cliente;

    @BeforeEach
    void conectar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void casosDeDemonstracaoDaAvaliacaoAteSairDaFila() {
        for (CasosDeDemonstracao.Caso caso : CasosDeDemonstracao.todos()) {
            caso.historico().transacoes().forEach(historico::registrar);
            HttpResponse<String> resposta = cliente.post("/avaliacoes", cliente.escrever(caso.transacao()), ANALISTA);
            assertThat(resposta.statusCode()).as(caso.nome()).isEqualTo(201);
        }

        assertThat(idsDaFila()).containsExactly("caso-demo-07", "caso-demo-02", "caso-demo-09");
        JsonNode detalhe = cliente.corpo(cliente.get("/casos/caso-demo-07", ANALISTA));
        assertThat(detalhe.get("estado").asString()).isEqualTo("PENDENTE");
        assertThat(detalhe.get("decisao").get("score").asInt()).isEqualTo(75);
        assertThat(detalhe.get("decisao").get("faixa").asString()).isEqualTo("ALTO");
        assertThat(detalhe.get("decisao").get("regrasAcionadas")).hasSize(4);
        assertThat(detalhe.get("trilha")).hasSize(1);

        assertThat(cliente.post("/casos/caso-demo-09/escalada",
                "{\"justificativa\":\"quero segunda opinião\"}", REVISOR).statusCode()).isEqualTo(200);
        assertThat(idsDaFila()).containsExactly("caso-demo-09", "caso-demo-07", "caso-demo-02");

        assertThat(cliente.post("/casos/caso-demo-07/recusa", JUSTIFICADO, REVISOR).statusCode()).isEqualTo(200);
        assertThat(cliente.post("/casos/caso-demo-02/aprovacao", JUSTIFICADO, REVISOR).statusCode()).isEqualTo(200);
        JsonNode concluido = cliente.corpo(cliente.post("/casos/caso-demo-09/aprovacao",
                "{\"justificativa\":\"viagem confirmada\"}", ADMIN));

        assertThat(idsDaFila()).isEmpty();
        assertThat(concluido.get("estado").asString()).isEqualTo("APROVADO");
        assertThat(valores(concluido.get("trilha"), "acao")).containsExactly("ABRIR", "ESCALAR", "APROVAR");
        assertThat(valores(concluido.get("trilha"), "autor")).containsExactly("sistema", "revisor-demo-01", "admin-demo-01");
        assertThat(concluido.get("trilha").get(2).get("em").asString()).matches("\\d{4}-\\d{2}-\\d{2}T.*Z");
        assertThat(cliente.corpo(cliente.get("/casos/caso-demo-09", ANALISTA))).isEqualTo(concluido);
    }

    @Test
    void avaliacaoDevolveAExplicacaoEOCasoAberto() {
        JsonNode medio = cliente.corpo(cliente.post("/avaliacoes", transacao("tx-medio", "650000", "BR"), ANALISTA));
        JsonNode baixo = cliente.corpo(cliente.post("/avaliacoes", transacao("tx-baixo", "1000", "BR"), ANALISTA));

        assertThat(medio.get("casoId").asString()).isEqualTo("caso-tx-medio");
        assertThat(medio.get("contaContida").asBoolean()).isFalse();
        assertThat(medio.get("decisao").get("score").asInt()).isEqualTo(35);
        assertThat(medio.get("decisao").get("faixa").asString()).isEqualTo("MEDIO");
        assertThat(medio.get("decisao").get("explicacao").asString()).startsWith("Risco MÉDIO (35/100)");
        assertThat(medio.get("decisao").get("contribuicoes").get(0).get("pontos").asInt()).isEqualTo(35);
        assertThat(medio.get("decisao").get("versaoDasRegras").asInt()).isEqualTo(1);
        assertThat(medio.get("decisao").get("versaoDoModeloDeScore").asInt()).isEqualTo(1);
        assertThat(baixo.get("casoId").isNull()).isTrue();
        assertThat(baixo.get("decisao").get("faixa").asString()).isEqualTo("BAIXO");
        assertThat(idsDaFila()).containsExactly("caso-tx-medio");
    }

    @Test
    void entradaInvalidaE400ComOMotivo() {
        cliente.assertProblema(cliente.post("/avaliacoes", "{malformado", ANALISTA), 400, null);
        cliente.assertProblema(cliente.post("/avaliacoes", transacao("tx-1", "1000", "brasil"), ANALISTA), 400,
                "país da transação tx-1 deve ter duas letras maiúsculas: brasil");
        cliente.assertProblema(cliente.post("/avaliacoes", transacao("tx-1", "null", "BR"), ANALISTA), 400,
                "valor da transação tx-1 é obrigatório");
        cliente.assertProblema(cliente.post("/avaliacoes", transacao("tx-1", "0", "BR"), ANALISTA), 400,
                "valor da transação tx-1 deve ser positivo");
        cliente.assertProblema(cliente.post("/avaliacoes",
                transacao("tx-1", "1000", "BR").replace("PAGAMENTO", "SAQUE"), ANALISTA), 400, null);
        cliente.assertProblema(cliente.post("/avaliacoes", transacao("t".repeat(65), "1000", "BR"), ANALISTA), 400,
                "id da transação excede 64 caracteres");
        cliente.assertProblema(cliente.post("/avaliacoes",
                transacao("tx-1", "1000", "BR").replace("\"id\":\"tx-1\"", "\"id\":null"), ANALISTA), 400,
                "id da transação é obrigatório");
        cliente.assertProblema(cliente.post("/avaliacoes",
                transacao("tx-1", "1000", "BR").replace("\"pais\"", "\"origem\":\"x\",\"pais\""), ANALISTA), 400, null);

        cliente.post("/avaliacoes", transacao("tx-1", "650000", "BR"), ANALISTA);
        cliente.assertProblema(cliente.post("/casos/caso-tx-1/aprovacao", "{\"justificativa\":\" \"}", REVISOR), 400,
                "justificativa para aprovar o caso caso-tx-1 é obrigatório");
        cliente.assertProblema(cliente.post("/casos/caso-tx-1/aprovacao",
                "{\"justificativa\":\"" + "j".repeat(501) + "\"}", REVISOR), 400, "justificativa excede 500 caracteres");
        cliente.assertProblema(cliente.post("/casos/caso-tx-1/recusa",
                "{\"revisor\":\"outra-pessoa\",\"justificativa\":\"fraude\"}", REVISOR), 400, null);
        cliente.assertProblema(cliente.post("/casos/caso-tx-1/escalada", "", REVISOR), 400, null);
        cliente.assertProblema(cliente.get("/casos/" + "c".repeat(65), ANALISTA), 400, "caso excede 64 caracteres");
        assertThat(cliente.corpo(cliente.get("/casos/caso-tx-1", ANALISTA)).get("trilha")).hasSize(1);
    }

    @Test
    void casoInexistenteE404() {
        cliente.assertProblema(cliente.get("/casos/caso-nenhum", ANALISTA), 404, "caso caso-nenhum não encontrado");
        cliente.assertProblema(cliente.post("/casos/caso-nenhum/aprovacao", JUSTIFICADO, REVISOR), 404,
                "caso caso-nenhum não encontrado");
        cliente.assertProblema(cliente.get("/rota-que-nao-existe", ANALISTA), 404, null);
    }

    @Test
    void acaoQueOEstadoNaoAceitaE409() {
        cliente.post("/avaliacoes", transacao("tx-1", "650000", "BR"), ANALISTA);
        cliente.post("/avaliacoes", transacao("tx-2", "650000", "BR"), ANALISTA);
        cliente.post("/casos/caso-tx-1/aprovacao", JUSTIFICADO, REVISOR);
        cliente.post("/casos/caso-tx-2/escalada", JUSTIFICADO, REVISOR);

        cliente.assertProblema(cliente.post("/casos/caso-tx-1/aprovacao", JUSTIFICADO, REVISOR), 409,
                "caso caso-tx-1 está APROVADO e não aceita APROVAR");
        cliente.assertProblema(cliente.post("/casos/caso-tx-2/escalada", JUSTIFICADO, ADMIN), 409,
                "caso caso-tx-2 está ESCALADO e não aceita ESCALAR");
    }

    @Test
    void revisoesSimultaneasPorHttpFazemUmaTransicaoEORestoE409() {
        cliente.post("/avaliacoes", transacao("tx-1", "650000", "BR"), ANALISTA);
        List<CompletableFuture<HttpResponse<String>>> respostas = new ArrayList<>();
        for (int vez = 0; vez < 8; vez++) {
            String acao = vez % 2 == 0 ? "aprovacao" : "recusa";
            respostas.add(cliente.http().sendAsync(cliente.requisicao("/casos/caso-tx-1/" + acao, REVISOR)
                    .POST(HttpRequest.BodyPublishers.ofString(JUSTIFICADO)).build(), HttpResponse.BodyHandlers.ofString()));
        }

        List<Integer> status = respostas.stream().map(CompletableFuture::join).map(HttpResponse::statusCode).toList();

        assertThat(status).filteredOn(codigo -> codigo == 200).hasSize(1);
        assertThat(status).filteredOn(codigo -> codigo == 409).hasSize(7);
        assertThat(cliente.corpo(cliente.get("/casos/caso-tx-1", ANALISTA)).get("trilha")).hasSize(2);
    }

    @Test
    void docsServeOSwaggerUiEOContratoSemCredencial() {
        HttpResponse<String> docs = cliente.comAutorizacao("GET", "/docs", "", null);
        assertThat(docs.statusCode()).isEqualTo(302);
        String interfaceGrafica = docs.headers().firstValue("Location").orElseThrow();
        assertThat(cliente.comAutorizacao("GET", URI.create(interfaceGrafica).getPath(), "", null).statusCode()).isEqualTo(200);

        JsonNode contrato = cliente.json(cliente.comAutorizacao("GET", "/docs/openapi.json", "", null).body());
        JsonNode caminhos = contrato.get("paths");
        assertThat(contrato.get("info").get("license").get("name").asString()).isEqualTo("MIT");
        assertThat(contrato.get("components").get("securitySchemes").get("basic").get("scheme").asString()).isEqualTo("basic");
        assertThat(caminhos.propertyNames()).containsExactlyInAnyOrder("/avaliacoes", "/casos", "/casos/{casoId}",
                "/casos/{casoId}/aprovacao", "/casos/{casoId}/recusa", "/casos/{casoId}/escalada",
                "/contas/{contaId}/contencao", "/contas/{contaId}/contencao/reversao", "/contencoes");
        assertThat(caminhos.get("/avaliacoes").get("post").get("responses").propertyNames()).contains("201", "400");
        assertThat(caminhos.get("/casos/{casoId}").get("get").get("responses").propertyNames()).contains("200", "404");
        for (String acao : List.of("aprovacao", "recusa", "escalada")) {
            JsonNode operacao = caminhos.get("/casos/{casoId}/" + acao).get("post");
            assertThat(operacao.get("responses").propertyNames()).as(acao).contains("200", "400", "403", "404", "409");
            assertThat(operacao.toString()).as(acao).doesNotContain("\"name\":\"quem\"");
        }
        assertThat(caminhos.get("/contas/{contaId}/contencao").get("post").get("responses").propertyNames())
                .contains("201", "400", "403", "409");
        assertThat(caminhos.get("/contas/{contaId}/contencao/reversao").get("post").get("responses").propertyNames())
                .contains("200", "403", "404", "409");
        assertThat(contrato.toString()).doesNotContain("/actuator");
    }

    private List<String> idsDaFila() {
        return valores(cliente.corpo(cliente.get("/casos", ANALISTA)), "id");
    }

    static String transacao(String id, String valor, String pais) {
        return transacao(id, "conta-exemplo-01", valor, pais);
    }

    static String transacao(String id, String conta, String valor, String pais) {
        return """
                {"id":"%s","contaId":"%s","valorEmCentavos":%s,"tipo":"PAGAMENTO","canal":"APLICATIVO",
                 "categoriaDoComerciante":"eletronicos","pais":"%s","ocorridaEm":"2026-03-10T14:30:00Z"}
                """.formatted(id, conta, valor, pais);
    }
}
