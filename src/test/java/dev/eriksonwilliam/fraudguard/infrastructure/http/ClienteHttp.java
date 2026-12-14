package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.CredenciaisDeTeste;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Cliente HTTP dos testes da API: credencial por papel e asserções de ProblemDetail. */
final class ClienteHttp {

    static final String PROBLEMA = "application/problem+json";

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final int porta;

    ClienteHttp(int porta) {
        this.porta = porta;
    }

    HttpResponse<String> get(String caminho, Papel papel) {
        return enviar(requisicao(caminho, papel).GET().build());
    }

    HttpResponse<String> post(String caminho, String corpo, Papel papel) {
        return enviar(requisicao(caminho, papel).POST(HttpRequest.BodyPublishers.ofString(corpo)).build());
    }

    /** Requisição com {@code Authorization} explícito, ou sem ele quando {@code null}. */
    HttpResponse<String> comAutorizacao(String metodo, String caminho, String corpo, String autorizacao) {
        HttpRequest.Builder construtor = HttpRequest.newBuilder(uri(caminho)).header("Content-Type", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.ofString(corpo));
        if (autorizacao != null) {
            construtor.header("Authorization", autorizacao);
        }
        return enviar(construtor.build());
    }

    HttpRequest.Builder requisicao(String caminho, Papel papel) {
        return HttpRequest.newBuilder(uri(caminho))
                .header("Content-Type", "application/json")
                .header("Authorization", CredenciaisDeTeste.basic(papel));
    }

    HttpResponse<String> enviar(HttpRequest requisicao) {
        try {
            return http.send(requisicao, HttpResponse.BodyHandlers.ofString());
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(erro);
        }
    }

    HttpClient http() {
        return http;
    }

    JsonNode corpo(HttpResponse<String> resposta) {
        assertThat(resposta.statusCode()).as(resposta.body()).isBetween(200, 201);
        return json.readTree(resposta.body());
    }

    JsonNode json(String texto) {
        return json.readTree(texto);
    }

    String escrever(Object valor) {
        return json.writeValueAsString(valor);
    }

    void assertProblema(HttpResponse<String> resposta, int status, String detalhe) {
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(status);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValue(PROBLEMA);
        JsonNode problema = json.readTree(resposta.body());
        assertThat(problema.get("status").asInt()).isEqualTo(status);
        assertThat(problema.get("title").asString()).isNotBlank();
        if (detalhe != null) {
            assertThat(problema.get("detail").asString()).isEqualTo(detalhe);
        }
        assertThat(resposta.body()).doesNotContain("Exception", "at dev.", "trace");
    }

    static List<String> valores(JsonNode lista, String campo) {
        return StreamSupport.stream(lista.spliterator(), false).map(item -> item.get(campo).asString()).toList();
    }

    private URI uri(String caminho) {
        return URI.create("http://127.0.0.1:" + porta + caminho);
    }
}
