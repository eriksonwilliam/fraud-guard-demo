package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static dev.eriksonwilliam.fraudguard.domain.Papel.ADMIN;
import static dev.eriksonwilliam.fraudguard.domain.Papel.ANALISTA;
import static dev.eriksonwilliam.fraudguard.domain.Papel.REVISOR;
import static dev.eriksonwilliam.fraudguard.infrastructure.http.ApiHttpTest.JUSTIFICADO;
import static dev.eriksonwilliam.fraudguard.infrastructure.http.ApiHttpTest.transacao;
import static dev.eriksonwilliam.fraudguard.infrastructure.http.ClienteHttp.valores;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.CredenciaisDeTeste;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;

/**
 * Autenticação, matriz de papéis e contenção por HTTP real (ADR-005). Cada
 * método recebe um contexto novo, porque casos e contenções ficam em memória.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SegurancaHttpTest {

    /** Rota, corpo e o papel mínimo que a alcança. */
    record Rota(String metodo, String caminho, String corpo, Papel minimo) {}

    static final List<Rota> ROTAS = List.of(
            new Rota("POST", "/avaliacoes", transacao("tx-matriz", "1000", "BR"), ANALISTA),
            new Rota("GET", "/casos", "", ANALISTA),
            new Rota("GET", "/casos/caso-x", "", ANALISTA),
            new Rota("POST", "/casos/caso-x/aprovacao", JUSTIFICADO, REVISOR),
            new Rota("POST", "/casos/caso-x/recusa", JUSTIFICADO, REVISOR),
            new Rota("POST", "/casos/caso-x/escalada", JUSTIFICADO, REVISOR),
            new Rota("POST", "/contas/conta-x/contencao/reversao", JUSTIFICADO, ADMIN),
            new Rota("GET", "/contencoes", "", ADMIN),
            new Rota("POST", "/contas/conta-x/contencao", JUSTIFICADO, ADMIN));

    @LocalServerPort
    private int porta;

    private ClienteHttp cliente;

    @BeforeEach
    void conectar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void semCredencialOuComCredencialErradaE401SemDizerQualFalhou() {
        String senhaErrada = basic(CredenciaisDeTeste.usuario(ADMIN), CredenciaisDeTeste.senha(ADMIN) + "x");
        String usuarioInexistente = basic("ninguem-demo-01", CredenciaisDeTeste.senha(ADMIN));
        List<String> corpos = new ArrayList<>();
        for (String autorizacao : new String[] {null, senhaErrada, usuarioInexistente, "Basic nao-e-base64!"}) {
            HttpResponse<String> resposta = cliente.comAutorizacao("GET", "/casos", "", autorizacao);

            cliente.assertProblema(resposta, 401, "credenciais ausentes ou inválidas");
            assertThat(resposta.headers().firstValue("WWW-Authenticate")).hasValue("Basic realm=\"fraud-guard-demo\"");
            corpos.add(resposta.body());
        }
        assertThat(corpos).containsOnly(corpos.getFirst());
    }

    @Test
    void cadaRotaExigeCredencialEOPapelMinimo() {
        for (Rota rota : ROTAS) {
            cliente.assertProblema(cliente.comAutorizacao(rota.metodo(), rota.caminho(), rota.corpo(), null), 401, null);
            for (Papel papel : Papel.values()) {
                HttpResponse<String> resposta = cliente.comAutorizacao(
                        rota.metodo(), rota.caminho(), rota.corpo(), CredenciaisDeTeste.basic(papel));
                String descricao = papel + " " + rota.metodo() + " " + rota.caminho();
                if (papel.compareTo(rota.minimo()) >= 0) {
                    assertThat(resposta.statusCode()).as(descricao).isNotIn(401, 403);
                } else {
                    cliente.assertProblema(resposta, 403, "o papel do usuário não permite esta operação");
                }
            }
        }
    }

    @Test
    void healthEDocsNaoExigemCredencial() {
        assertThat(cliente.comAutorizacao("GET", "/actuator/health/readiness", "", null).statusCode()).isEqualTo(200);
        assertThat(cliente.comAutorizacao("GET", "/docs/openapi.json", "", null).statusCode()).isEqualTo(200);
        assertThat(cliente.comAutorizacao("GET", "/actuator/env", "", null).statusCode()).isEqualTo(404);
    }

    @Test
    void casoEscaladoSoAdminConcluiEOAutorVemDaCredencial() {
        cliente.post("/avaliacoes", transacao("tx-1", "650000", "BR"), ANALISTA);
        cliente.post("/casos/caso-tx-1/escalada", "{\"justificativa\":\"fora da minha alçada\"}", REVISOR);

        cliente.assertProblema(cliente.post("/casos/caso-tx-1/aprovacao", JUSTIFICADO, REVISOR), 403,
                "caso caso-tx-1 está ESCALADO e só ADMIN o conclui");
        JsonNode concluido = cliente.corpo(cliente.post("/casos/caso-tx-1/recusa", JUSTIFICADO, ADMIN));

        assertThat(concluido.get("estado").asString()).isEqualTo("RECUSADO");
        assertThat(valores(concluido.get("trilha"), "autor")).containsExactly("sistema", "revisor-demo-01", "admin-demo-01");
    }

    @Test
    void contencaoAplicaReverteEFicaAuditada() {
        JsonNode aplicada = cliente.corpo(cliente.post("/contas/conta-exemplo-01/contencao",
                "{\"justificativa\":\"rajada suspeita\"}", ADMIN));
        assertThat(aplicada.get("ativa").asBoolean()).isTrue();
        cliente.assertProblema(cliente.post("/contas/conta-exemplo-01/contencao", JUSTIFICADO, ADMIN), 409,
                "conta conta-exemplo-01 já está contida");

        JsonNode contida = cliente.corpo(cliente.post("/avaliacoes", transacao("tx-1", "650000", "BR"), ANALISTA));
        JsonNode livre = cliente.corpo(cliente.post("/avaliacoes",
                transacao("tx-2", "conta-exemplo-02", "650000", "BR"), ANALISTA));
        assertThat(contida.get("contaContida").asBoolean()).isTrue();
        assertThat(contida.get("decisao").get("score").asInt()).isEqualTo(35);
        assertThat(livre.get("contaContida").asBoolean()).isFalse();

        JsonNode revertida = cliente.corpo(cliente.post("/contas/conta-exemplo-01/contencao/reversao",
                "{\"justificativa\":\"titular confirmou as compras\"}", ADMIN));
        assertThat(revertida.get("ativa").asBoolean()).isFalse();
        cliente.assertProblema(cliente.post("/contas/conta-exemplo-01/contencao/reversao", JUSTIFICADO, ADMIN), 409,
                "conta conta-exemplo-01 não está contida");
        cliente.assertProblema(cliente.post("/contas/conta-nunca/contencao/reversao", JUSTIFICADO, ADMIN), 404,
                "conta conta-nunca nunca foi contida");
        cliente.assertProblema(cliente.post("/contas/conta-exemplo-01/contencao", "{\"justificativa\":\"\"}", ADMIN), 400,
                "justificativa da contenção é obrigatório");
        assertThat(cliente.corpo(cliente.post("/avaliacoes", transacao("tx-3", "1000", "BR"), ANALISTA))
                .get("contaContida").asBoolean()).isFalse();
        cliente.corpo(cliente.post("/contas/conta-exemplo-01/contencao", "{\"justificativa\":\"nova suspeita\"}", ADMIN));

        JsonNode auditoria = cliente.corpo(cliente.get("/contencoes", ADMIN));
        assertThat(auditoria).hasSize(1);
        JsonNode trilha = auditoria.get(0).get("trilha");
        assertThat(valores(trilha, "acao")).containsExactly("APLICAR", "REVERTER", "APLICAR");
        assertThat(valores(trilha, "autor")).containsOnly("admin-demo-01");
        assertThat(valores(trilha, "papel")).containsOnly("ADMIN");
        assertThat(valores(trilha, "justificativa"))
                .containsExactly("rajada suspeita", "titular confirmou as compras", "nova suspeita");
        assertThat(trilha.get(0).get("em").asString()).matches("\\d{4}-\\d{2}-\\d{2}T.*Z");
    }

    @Test
    void contencoesSimultaneasDaMesmaContaAplicamUmaVez() {
        List<CompletableFuture<HttpResponse<String>>> respostas = new ArrayList<>();
        for (int vez = 0; vez < 8; vez++) {
            respostas.add(cliente.http().sendAsync(cliente.requisicao("/contas/conta-exemplo-01/contencao", ADMIN)
                    .POST(HttpRequest.BodyPublishers.ofString(JUSTIFICADO)).build(), HttpResponse.BodyHandlers.ofString()));
        }

        List<Integer> status = respostas.stream().map(CompletableFuture::join).map(HttpResponse::statusCode).toList();

        assertThat(status).filteredOn(codigo -> codigo == 201).hasSize(1);
        assertThat(status).filteredOn(codigo -> codigo == 409).hasSize(7);
        assertThat(cliente.corpo(cliente.get("/contencoes", ADMIN)).get(0).get("trilha")).hasSize(1);
    }

    private static String basic(String usuario, String senha) {
        return "Basic " + Base64.getEncoder().encodeToString((usuario + ":" + senha).getBytes());
    }
}
