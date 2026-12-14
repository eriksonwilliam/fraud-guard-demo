package dev.eriksonwilliam.fraudguard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Garante a direção das dependências da arquitetura hexagonal lendo os imports
 * do código-fonte: o domínio não conhece framework nem as camadas de fora, e a
 * aplicação não conhece a infraestrutura. Feito sobre o texto dos imports, sem
 * biblioteca de análise de bytecode.
 */
class FronteiraDeCamadasTest {

    static final Path RAIZ = Path.of("src", "main", "java", "dev", "eriksonwilliam", "fraudguard");
    static final String BASE = "dev.eriksonwilliam.fraudguard";

    static final List<String> PROIBIDOS_NO_DOMINIO = List.of(
            "org.springframework.", "jakarta.", BASE + ".application.", BASE + ".infrastructure.");
    /**
     * A aplicação também não conhece framework, log nem métrica: avisa a porta
     * {@code Telemetria}, e o adapter decide o que vira log e métrica (ADR-006).
     */
    static final List<String> PROIBIDOS_NA_APLICACAO = List.of(
            BASE + ".infrastructure.", "org.springframework.", "jakarta.", "org.slf4j.", "io.micrometer.");

    /**
     * Fronteira entre os contextos (ADR-003): a revisão humana depende da
     * decisão, nunca o contrário. Avaliação e score não sabem que a revisão existe.
     */
    static final List<String> CONTEXTO_DA_AVALIACAO = List.of("regras", "score", "decisao");
    static final List<String> PROIBIDOS_NA_AVALIACAO = List.of(BASE + ".domain.revisao.");

    /**
     * Fronteira da contenção (ADR-005): ela é um contexto à parte. Avaliação,
     * score e revisão não sabem que ela existe; só a borda HTTP junta os dois.
     */
    static final List<String> CONTEXTOS_SEM_CONTENCAO = List.of("regras", "score", "decisao", "revisao");
    static final List<String> PROIBIDOS_SEM_CONTENCAO = List.of(BASE + ".domain.contencao.");

    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([\\w.]+(?:\\.\\*)?)\\s*;", Pattern.MULTILINE);

    @Test
    void dominioNaoDependeDeFrameworkNemDeOutrasCamadas() {
        assertThat(violacoes(RAIZ.resolve("domain"), PROIBIDOS_NO_DOMINIO)).isEmpty();
    }

    @Test
    void aplicacaoNaoDependeDaInfraestruturaNemDeFrameworkLogOuMetrica() {
        assertThat(violacoes(RAIZ.resolve("application"), PROIBIDOS_NA_APLICACAO)).isEmpty();
    }

    @Test
    void avaliacaoEScoreNaoDependemDaRevisao() {
        for (String pacote : CONTEXTO_DA_AVALIACAO) {
            assertThat(violacoes(RAIZ.resolve("domain").resolve(pacote), PROIBIDOS_NA_AVALIACAO)).as(pacote).isEmpty();
        }
    }

    @Test
    void avaliacaoScoreERevisaoNaoDependemDaContencao() {
        for (String pacote : CONTEXTOS_SEM_CONTENCAO) {
            assertThat(violacoes(RAIZ.resolve("domain").resolve(pacote), PROIBIDOS_SEM_CONTENCAO)).as(pacote).isEmpty();
        }
    }

    /**
     * A borda HTTP é casca fina (ADR-004): fala com os casos de uso e com o
     * domínio, nunca direto com outro adapter (memória, eventos, leitores).
     */
    @Test
    void bordaHttpNaoUsaOutrosAdapters() throws IOException {
        List<String> outrosAdapters;
        try (Stream<Path> pastas = Files.list(RAIZ.resolve("infrastructure"))) {
            outrosAdapters = pastas.filter(Files::isDirectory)
                    .map(pasta -> pasta.getFileName().toString())
                    .filter(nome -> !nome.equals("http"))
                    .map(nome -> BASE + ".infrastructure." + nome + ".")
                    .toList();
        }

        assertThat(outrosAdapters).contains(BASE + ".infrastructure.memoria.", BASE + ".infrastructure.seguranca.");
        assertThat(violacoes(RAIZ.resolve("infrastructure").resolve("http"), outrosAdapters)).isEmpty();
    }

    @Test
    void asTresCamadasExistem() {
        for (String camada : List.of("domain", "application", "infrastructure")) {
            assertThat(RAIZ.resolve(camada).resolve("package-info.java")).as(camada).isRegularFile();
        }
    }

    @Test
    void detectaImportProibidoInclusiveEstatico(@TempDir Path pasta) throws IOException {
        Files.writeString(pasta.resolve("Regra.java"), """
                package dev.eriksonwilliam.fraudguard.domain;

                import java.util.List;
                import org.springframework.stereotype.Component;
                import static dev.eriksonwilliam.fraudguard.infrastructure.Relogio.agora;
                """);

        assertThat(violacoes(pasta, PROIBIDOS_NO_DOMINIO)).containsExactly(
                "Regra.java -> org.springframework.stereotype.Component",
                "Regra.java -> dev.eriksonwilliam.fraudguard.infrastructure.Relogio.agora");
    }

    @Test
    void ignoraArquivosQueNaoSaoJava(@TempDir Path pasta) throws IOException {
        Files.writeString(pasta.resolve("notas.md"), "import org.springframework.Foo;\n");

        assertThat(violacoes(pasta, PROIBIDOS_NO_DOMINIO)).isEmpty();
    }

    @Test
    void pastaInexistenteEhFalhaENaoSucessoSilencioso(@TempDir Path pasta) {
        Path inexistente = pasta.resolve("nao-existe");

        assertThatThrownBy(() -> violacoes(inexistente, PROIBIDOS_NO_DOMINIO))
                .isInstanceOf(UncheckedIOException.class);
    }

    static List<String> violacoes(Path pasta, List<String> proibidos) {
        try (Stream<Path> arquivos = Files.walk(pasta)) {
            return arquivos.filter(arquivo -> arquivo.toString().endsWith(".java"))
                    .sorted()
                    .flatMap(arquivo -> importsDe(arquivo).stream()
                            .filter(importado -> proibidos.stream().anyMatch(importado::startsWith))
                            .map(importado -> pasta.relativize(arquivo) + " -> " + importado))
                    .toList();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    private static List<String> importsDe(Path arquivo) {
        try {
            Matcher matcher = IMPORT.matcher(Files.readString(arquivo));
            return matcher.results().map(resultado -> resultado.group(1)).toList();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
