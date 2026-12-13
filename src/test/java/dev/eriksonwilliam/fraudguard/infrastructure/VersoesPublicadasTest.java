package dev.eriksonwilliam.fraudguard.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.infrastructure.score.LeitorDeModeloDeScore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Versão publicada de regras ou de modelo de score é imutável, como migração
 * aplicada: uma decisão antiga só pode ser reproduzida se as versões que ela
 * registrou ainda disserem exatamente o que diziam. Mudar algo é publicar a
 * versão seguinte e acrescentar o hash dela aqui.
 */
class VersoesPublicadasTest {

    static final Path RECURSOS = Path.of("src", "main", "resources");

    /** SHA-256 de cada conjunto de regras publicado. Só se acrescenta; nunca se altera uma linha. */
    static final Map<Integer, String> REGRAS_PUBLICADAS = Map.of(
            1, "c18e4f72405ecb5790758197e25c01f82d4ea5cf73e057e9830e5d0e159431b1");

    /** SHA-256 de cada modelo de score publicado. Só se acrescenta; nunca se altera uma linha. */
    static final Map<Integer, String> MODELOS_PUBLICADOS = Map.of(
            1, "4c654ee8fb259cb832621ae70c4b564df6fcd20a45d45d2858fce6469b9f0923");

    @Test
    void nenhumConjuntoDeRegrasPublicadoFoiAlterado() throws Exception {
        assertThat(hashesNoDisco("regras", Pattern.compile("conjunto-v(\\d+)\\.json")))
                .isEqualTo(new TreeMap<>(REGRAS_PUBLICADAS));
    }

    @Test
    void nenhumModeloDeScorePublicadoFoiAlterado() throws Exception {
        assertThat(hashesNoDisco("score", Pattern.compile("modelo-v(\\d+)\\.json")))
                .isEqualTo(new TreeMap<>(MODELOS_PUBLICADOS));
    }

    @Test
    void versoesSaoContinuasAPartirDeUmECadaUmaCarrega() {
        LeitorDeConjuntoDeRegras regras = new LeitorDeConjuntoDeRegras("regras");
        for (int versao = 1; versao <= REGRAS_PUBLICADAS.size(); versao++) {
            assertThat(REGRAS_PUBLICADAS).containsKey(versao);
            assertThat(regras.ler(versao).versao()).isEqualTo(versao);
        }
        LeitorDeModeloDeScore modelos = new LeitorDeModeloDeScore("score");
        for (int versao = 1; versao <= MODELOS_PUBLICADOS.size(); versao++) {
            assertThat(MODELOS_PUBLICADOS).containsKey(versao);
            assertThat(modelos.ler(versao).versao()).isEqualTo(versao);
        }
    }

    private static Map<Integer, String> hashesNoDisco(String pasta, Pattern padrao)
            throws IOException, NoSuchAlgorithmException {
        Path diretorio = RECURSOS.resolve(pasta);
        Map<Integer, String> hashes = new TreeMap<>();
        try (Stream<Path> arquivos = Files.list(diretorio)) {
            for (Path arquivo : arquivos.toList()) {
                Matcher nome = padrao.matcher(arquivo.getFileName().toString());
                assertThat(nome.matches()).as("arquivo fora do padrão em %s: %s", diretorio, arquivo).isTrue();
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(arquivo));
                hashes.put(Integer.parseInt(nome.group(1)), HexFormat.of().formatHex(digest));
            }
        }
        return hashes;
    }
}
