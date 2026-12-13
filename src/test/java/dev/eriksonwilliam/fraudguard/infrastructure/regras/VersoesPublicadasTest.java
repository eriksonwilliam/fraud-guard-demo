package dev.eriksonwilliam.fraudguard.infrastructure.regras;

import static org.assertj.core.api.Assertions.assertThat;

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
 * Versão publicada do conjunto de regras é imutável, como migração aplicada:
 * uma avaliação antiga só pode ser reproduzida se a versão que ela registrou
 * ainda disser exatamente o que dizia. Mudar regra ou parâmetro é publicar
 * {@code conjunto-v<N+1>.json} e acrescentar o hash dela aqui.
 */
class VersoesPublicadasTest {

    static final Path PASTA = Path.of("src", "main", "resources", "regras");
    static final Pattern NOME = Pattern.compile("conjunto-v(\\d+)\\.json");

    /** SHA-256 de cada versão publicada. Só se acrescenta; nunca se altera uma linha. */
    static final Map<Integer, String> PUBLICADAS = Map.of(
            1, "c18e4f72405ecb5790758197e25c01f82d4ea5cf73e057e9830e5d0e159431b1");

    @Test
    void nenhumaVersaoPublicadaFoiAlterada() throws Exception {
        assertThat(hashesNoDisco()).isEqualTo(new TreeMap<>(PUBLICADAS));
    }

    @Test
    void versoesSaoContinuasAPartirDeUmECadaUmaCarrega() {
        LeitorDeConjuntoDeRegras leitor = new LeitorDeConjuntoDeRegras("regras");
        for (int versao = 1; versao <= PUBLICADAS.size(); versao++) {
            assertThat(PUBLICADAS).containsKey(versao);
            assertThat(leitor.ler(versao).versao()).isEqualTo(versao);
        }
    }

    private static Map<Integer, String> hashesNoDisco() throws IOException, NoSuchAlgorithmException {
        Map<Integer, String> hashes = new TreeMap<>();
        try (Stream<Path> arquivos = Files.list(PASTA)) {
            for (Path arquivo : arquivos.toList()) {
                Matcher nome = NOME.matcher(arquivo.getFileName().toString());
                assertThat(nome.matches()).as("arquivo fora do padrão em %s: %s", PASTA, arquivo).isTrue();
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(arquivo));
                hashes.put(Integer.parseInt(nome.group(1)), HexFormat.of().formatHex(digest));
            }
        }
        return hashes;
    }
}
