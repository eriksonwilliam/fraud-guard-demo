package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A API de negócio por HTTP real, numa porta aleatória: o fluxo dos casos de
 * demonstração, cada status de erro em ProblemDetail e o contrato em /docs.
 *
 * <p>Histórico, decisões e casos ficam em memória no contexto Spring; cada
 * método recebe um contexto novo para não herdar o estado do outro.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ApiHttpTest {

    private static final String PROBLEMA = "application/problem+json";
    private static final String JUSTIFICADO = "{\"revisor\":\"revisor-demo-01\",\"justificativa\":\"conferido\"}";

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @LocalServerPort
    private int porta;

    @Autowired
    private HistoricoDeTransacoes historico;

    @Test
    void casosDeDemonstracaoDaAvaliacaoAteSairDaFila() throws Exception {
        for (CasosDeDemonstracao.Caso caso : CasosDeDemonstracao.todos()) {
            caso.historico().transacoes().forEach(historico::registrar);
            HttpResponse<String> resposta = post("/avaliacoes", json.writeValueAsString(caso.transacao()));
            assertThat(resposta.statusCode()).as(caso.nome()).isEqualTo(201);
        }

        assertThat(idsDaFila()).containsExactly("caso-demo-07", "caso-demo-02", "caso-demo-09");
        JsonNode detalhe = corpo(get("/casos/caso-demo-07"));
        assertThat(detalhe.get("estado").asString()).isEqualTo("PENDENTE");
        assertThat(detalhe.get("decisao").get("score").asInt()).isEqualTo(75);
        assertThat(detalhe.get("decisao").get("faixa").asString()).isEqualTo("ALTO");
        assertThat(detalhe.get("decisao").get("regrasAcionadas")).hasSize(4);
        assertThat(detalhe.get("trilha")).hasSize(1);

        assertThat(post("/casos/caso-demo-09/escalada",
                "{\"revisor\":\"revisor-demo-01\",\"justificativa\":\"quero segunda opinião\"}").statusCode()).isEqualTo(200);
        assertThat(idsDaFila()).containsExactly("caso-demo-09", "caso-demo-07", "caso-demo-02");

        assertThat(post("/casos/caso-demo-07/recusa", JUSTIFICADO).statusCode()).isEqualTo(200);
        assertThat(post("/casos/caso-demo-02/aprovacao", JUSTIFICADO).statusCode()).isEqualTo(200);
        JsonNode concluido = corpo(post("/casos/caso-demo-09/aprovacao",
                "{\"revisor\":\"revisor-demo-02\",\"justificativa\":\"viagem confirmada\"}"));

        assertThat(idsDaFila()).isEmpty();
        assertThat(concluido.get("estado").asString()).isEqualTo("APROVADO");
        assertThat(valores(concluido.get("trilha"), "acao")).containsExactly("ABRIR", "ESCALAR", "APROVAR");
        assertThat(valores(concluido.get("trilha"), "autor")).containsExactly("sistema", "revisor-demo-01", "revisor-demo-02");
        assertThat(concluido.get("trilha").get(2).get("em").asString()).matches("\\d{4}-\\d{2}-\\d{2}T.*Z");
        assertThat(corpo(get("/casos/caso-demo-09"))).isEqualTo(concluido);
    }

    @Test
    void avaliacaoDevolveAExplicacaoEOCasoAberto() throws Exception {
        JsonNode medio = corpo(post("/avaliacoes", transacao("tx-medio", "650000", "BR")));
        JsonNode baixo = corpo(post("/avaliacoes", transacao("tx-baixo", "1000", "BR")));

        assertThat(medio.get("casoId").asString()).isEqualTo("caso-tx-medio");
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
    void entradaInvalidaE400ComOMotivo() throws Exception {
        assertProblema(post("/avaliacoes", "{malformado"), 400, null);
        assertProblema(post("/avaliacoes", transacao("tx-1", "1000", "brasil")), 400,
                "país da transação tx-1 deve ter duas letras maiúsculas: brasil");
        assertProblema(post("/avaliacoes", transacao("tx-1", "null", "BR")), 400, "valor da transação tx-1 é obrigatório");
        assertProblema(post("/avaliacoes", transacao("tx-1", "0", "BR")), 400, "valor da transação tx-1 deve ser positivo");
        assertProblema(post("/avaliacoes", transacao("tx-1", "1000", "BR").replace("PAGAMENTO", "SAQUE")), 400, null);

        post("/avaliacoes", transacao("tx-1", "650000", "BR"));
        assertProblema(post("/casos/caso-tx-1/aprovacao", "{\"revisor\":\"revisor-demo-01\",\"justificativa\":\" \"}"), 400,
                "justificativa para aprovar o caso caso-tx-1 é obrigatório");
        assertProblema(post("/casos/caso-tx-1/recusa", "{\"justificativa\":\"fraude\"}"), 400, "revisor é obrigatório");
        assertProblema(post("/casos/caso-tx-1/escalada", ""), 400, null);
        assertThat(corpo(get("/casos/caso-tx-1")).get("trilha")).hasSize(1);
    }

    @Test
    void casoInexistenteE404() throws Exception {
        assertProblema(get("/casos/caso-nenhum"), 404, "caso caso-nenhum não encontrado");
        assertProblema(post("/casos/caso-nenhum/aprovacao", JUSTIFICADO), 404, "caso caso-nenhum não encontrado");
        assertProblema(get("/rota-que-nao-existe"), 404, null);
    }

    @Test
    void acaoQueOEstadoNaoAceitaE409() throws Exception {
        post("/avaliacoes", transacao("tx-1", "650000", "BR"));
        post("/avaliacoes", transacao("tx-2", "650000", "BR"));
        post("/casos/caso-tx-1/aprovacao", JUSTIFICADO);
        post("/casos/caso-tx-2/escalada", JUSTIFICADO);

        assertProblema(post("/casos/caso-tx-1/aprovacao", JUSTIFICADO), 409,
                "caso caso-tx-1 está APROVADO e não aceita APROVAR");
        assertProblema(post("/casos/caso-tx-2/escalada", JUSTIFICADO), 409,
                "caso caso-tx-2 está ESCALADO e não aceita ESCALAR");
    }

    @Test
    void revisoesSimultaneasPorHttpFazemUmaTransicaoEORestoE409() throws Exception {
        post("/avaliacoes", transacao("tx-1", "650000", "BR"));
        List<CompletableFuture<HttpResponse<String>>> respostas = new ArrayList<>();
        for (int vez = 0; vez < 8; vez++) {
            String acao = vez % 2 == 0 ? "aprovacao" : "recusa";
            respostas.add(http.sendAsync(requisicao("/casos/caso-tx-1/" + acao)
                    .POST(HttpRequest.BodyPublishers.ofString(JUSTIFICADO)).build(), HttpResponse.BodyHandlers.ofString()));
        }

        List<Integer> status = respostas.stream().map(CompletableFuture::join).map(HttpResponse::statusCode).toList();

        assertThat(status).filteredOn(codigo -> codigo == 200).hasSize(1);
        assertThat(status).filteredOn(codigo -> codigo == 409).hasSize(7);
        assertThat(corpo(get("/casos/caso-tx-1")).get("trilha")).hasSize(2);
    }

    @Test
    void docsServeOSwaggerUiEOContratoComTodasAsRotas() throws Exception {
        HttpResponse<String> docs = get("/docs");
        assertThat(docs.statusCode()).isEqualTo(302);
        String interface_ = docs.headers().firstValue("Location").orElseThrow();
        assertThat(get(URI.create(interface_).getPath()).statusCode()).isEqualTo(200);

        JsonNode contrato = corpo(get("/docs/openapi.json"));
        JsonNode caminhos = contrato.get("paths");
        assertThat(contrato.get("info").get("license").get("name").asString()).isEqualTo("MIT");
        assertThat(caminhos.propertyNames()).containsExactlyInAnyOrder("/avaliacoes", "/casos", "/casos/{casoId}",
                "/casos/{casoId}/aprovacao", "/casos/{casoId}/recusa", "/casos/{casoId}/escalada");
        assertThat(caminhos.get("/avaliacoes").get("post").get("responses").propertyNames()).contains("201", "400");
        assertThat(caminhos.get("/casos/{casoId}").get("get").get("responses").propertyNames()).contains("200", "404");
        for (String acao : List.of("aprovacao", "recusa", "escalada")) {
            assertThat(caminhos.get("/casos/{casoId}/" + acao).get("post").get("responses").propertyNames())
                    .as(acao).contains("200", "400", "404", "409");
        }
        assertThat(contrato.toString()).doesNotContain("/actuator");
    }

    private List<String> idsDaFila() throws IOException, InterruptedException {
        return valores(corpo(get("/casos")), "id");
    }

    private static List<String> valores(JsonNode lista, String campo) {
        return StreamSupport.stream(lista.spliterator(), false).map(item -> item.get(campo).asString()).toList();
    }

    private static String transacao(String id, String valor, String pais) {
        return """
                {"id":"%s","contaId":"conta-exemplo-01","valorEmCentavos":%s,"tipo":"PAGAMENTO","canal":"APLICATIVO",
                 "categoriaDoComerciante":"eletronicos","pais":"%s","ocorridaEm":"2026-03-10T14:30:00Z"}
                """.formatted(id, valor, pais);
    }

    private void assertProblema(HttpResponse<String> resposta, int status, String detalhe) {
        assertThat(resposta.statusCode()).isEqualTo(status);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValue(PROBLEMA);
        JsonNode problema = json.readTree(resposta.body());
        assertThat(problema.get("status").asInt()).isEqualTo(status);
        assertThat(problema.get("title").asString()).isNotBlank();
        if (detalhe != null) {
            assertThat(problema.get("detail").asString()).isEqualTo(detalhe);
        }
        assertThat(resposta.body()).doesNotContain("Exception", "at dev.", "trace");
    }

    private JsonNode corpo(HttpResponse<String> resposta) {
        assertThat(resposta.statusCode()).as(resposta.body()).isBetween(200, 201);
        return json.readTree(resposta.body());
    }

    private HttpResponse<String> get(String caminho) throws IOException, InterruptedException {
        return http.send(requisicao(caminho).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String caminho, String corpo) throws IOException, InterruptedException {
        return http.send(requisicao(caminho).POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder requisicao(String caminho) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + caminho))
                .header("Content-Type", "application/json");
    }
}
