package dev.eriksonwilliam.fraudguard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Critério de aceite de toda fase: nenhum dado real, credencial ou segredo no
 * repositório. Varre cada arquivo de texto que o git versionaria (rastreado ou
 * novo, respeitando o .gitignore) atrás de documento formatado, número de
 * cartão válido pelo Luhn, chave privada, token de nuvem e e-mail fora dos
 * domínios reservados para exemplo (RFC 2606).
 *
 * <p>Os exemplos dos testes de detecção são montados em tempo de execução para
 * que este próprio arquivo não contenha nada que a varredura acusaria.
 */
class SemDadoRealTest {

    static final Map<String, Pattern> PADROES = Map.of(
            "CPF formatado", Pattern.compile("\\b\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}\\b"),
            "CNPJ formatado", Pattern.compile("\\b\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}\\b"),
            "chave privada", Pattern.compile("-----BEGIN (?:[A-Z]+ )*PRIVATE KEY-----"),
            "chave de acesso AWS", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b"),
            "token do GitHub", Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{36}\\b"));

    static final Pattern CARTAO = Pattern.compile("\\b(?:\\d{13,19}|\\d{4}(?:[ -]\\d{4}){3})\\b");
    static final Pattern EMAIL = Pattern.compile("\\b[\\w.+-]+@([\\w-]+(?:\\.[\\w-]+)+)\\b");
    static final Pattern DOMINIO_DE_EXEMPLO = Pattern.compile("(?:.*\\.)?example\\.(?:com|org|net)|.*\\.(?:test|example|invalid|localhost)");

    @Test
    void repositorioNaoTemDadoRealNemSegredo() {
        List<String> achados = new ArrayList<>();
        for (Path arquivo : arquivosVersionaveis()) {
            texto(arquivo).ifPresent(conteudo -> achados.addAll(
                    achados(conteudo).stream().map(achado -> arquivo + ": " + achado).toList()));
        }

        assertThat(achados).isEmpty();
    }

    @Test
    void detectaDocumentosFormatados() {
        String cpf = String.join(".", "123", "456", "789") + "-09";
        String cnpj = "12." + "345.678/0001-" + "95";

        assertThat(achados("cpf " + cpf + " cnpj " + cnpj))
                .containsExactlyInAnyOrder("CPF formatado", "CNPJ formatado");
    }

    @Test
    void detectaCartaoSomenteQuandoPassaNoLuhn() {
        String valido = "4111" + "1111".repeat(3);
        String validoComEspacos = String.join(" ", "4111", "1111", "1111", "1111");
        String invalido = "4111" + "1111".repeat(2) + "1112";

        assertThat(achados(valido)).containsExactly("número de cartão");
        assertThat(achados(validoComEspacos)).containsExactly("número de cartão");
        assertThat(achados(invalido)).isEmpty();
    }

    @Test
    void detectaChavesETokens() {
        String chave = "-----BEGIN " + "RSA PRIVATE KEY-----";
        String aws = "AKIA" + "ABCDEFGHIJKLMNOP";
        String github = "ghp_" + "a".repeat(36);

        assertThat(achados(chave + "\n" + aws + "\n" + github))
                .containsExactlyInAnyOrder("chave privada", "chave de acesso AWS", "token do GitHub");
    }

    @Test
    void emailSoEhPermitidoEmDominioReservadoParaExemplo() {
        String arroba = "@";

        assertThat(achados("analista" + arroba + "example.com revisor" + arroba + "banco.example.org x" + arroba + "fraude.test"))
                .isEmpty();
        assertThat(achados("pessoa" + arroba + "empresa.com.br")).containsExactly("e-mail real");
    }

    @Test
    void textoComumNaoGeraAchado() {
        assertThat(achados("versão 4.2.0, porta 8080, 100% de cobertura, 2026-12-13T00:00:00Z")).isEmpty();
    }

    @Test
    void luhnConfereODigitoVerificador() {
        assertThat(luhnValido("79927398713")).isTrue();
        assertThat(luhnValido("79927398710")).isFalse();
    }

    @Test
    void arquivoBinarioEhIgnorado() throws IOException {
        Path binario = Files.createTempFile("binario", ".bin");
        try {
            Files.write(binario, new byte[] {'4', '1', 0, '1'});
            assertThat(texto(binario)).isEmpty();
        } finally {
            Files.delete(binario);
        }
    }

    @Test
    void arquivoIlegivelEhFalhaENaoSucessoSilencioso() {
        assertThatThrownBy(() -> texto(Path.of("nao-existe.txt"))).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void falhaDoGitInterrompeAVarredura() {
        assertThatThrownBy(() -> executar(List.of("git", "comando-que-nao-existe")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("comando-que-nao-existe");
    }

    static List<String> achados(String conteudo) {
        List<String> achados = new ArrayList<>();
        PADROES.forEach((nome, padrao) -> {
            if (padrao.matcher(conteudo).find()) {
                achados.add(nome);
            }
        });
        Matcher cartao = CARTAO.matcher(conteudo);
        if (cartao.results().anyMatch(numero -> luhnValido(numero.group().replaceAll("[ -]", "")))) {
            achados.add("número de cartão");
        }
        Matcher email = EMAIL.matcher(conteudo);
        if (email.results().anyMatch(endereco -> !DOMINIO_DE_EXEMPLO.matcher(endereco.group(1)).matches())) {
            achados.add("e-mail real");
        }
        return achados;
    }

    static boolean luhnValido(String digitos) {
        int soma = 0;
        boolean dobrar = false;
        for (int i = digitos.length() - 1; i >= 0; i--) {
            int digito = digitos.charAt(i) - '0';
            if (dobrar) {
                digito = digito * 2 > 9 ? digito * 2 - 9 : digito * 2;
            }
            soma += digito;
            dobrar = !dobrar;
        }
        return soma % 10 == 0;
    }

    static Optional<String> texto(Path arquivo) {
        try {
            byte[] bytes = Files.readAllBytes(arquivo);
            for (byte b : bytes) {
                if (b == 0) {
                    return Optional.empty();
                }
            }
            return Optional.of(new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    static List<Path> arquivosVersionaveis() {
        return executar(List.of("git", "ls-files", "--cached", "--others", "--exclude-standard")).stream()
                .map(Path::of)
                .filter(Files::isRegularFile)
                .toList();
    }

    static List<String> executar(List<String> comando) {
        try {
            Process processo = new ProcessBuilder(comando).redirectErrorStream(true).start();
            String saida = new String(processo.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (processo.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", comando) + " falhou: " + saida);
            }
            return saida.lines().toList();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(erro);
        }
    }
}
