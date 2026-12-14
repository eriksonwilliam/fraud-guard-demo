package dev.eriksonwilliam.fraudguard.domain.revisao;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FilaTest {

    private final Caso escaladoBaixo = Caso.abrir(decisaoComScore("escalado", 30), T0.plusSeconds(50))
            .escalar(revisor("revisor-demo-01"), "fora da alçada", T0.plusSeconds(60));
    private final Caso alto = Caso.abrir(decisaoComScore("alto", 80), T0.plusSeconds(40));
    private final Caso medioAntigo = Caso.abrir(decisaoComScore("medio-antigo", 40), T0);
    private final Caso medioNovo = Caso.abrir(decisaoComScore("medio-novo", 40), T0.plusSeconds(10));
    private final Caso empateA = Caso.abrir(decisaoComScore("empate-a", 35), T0);
    private final Caso empateB = Caso.abrir(decisaoComScore("empate-b", 35), T0);
    private final Caso aprovado = Caso.abrir(decisaoComScore("aprovado", 90), T0)
            .aprovar(revisor("revisor-demo-01"), "conferido", T0.plusSeconds(5));
    private final Caso recusado = Caso.abrir(decisaoComScore("recusado", 95), T0)
            .recusar(revisor("revisor-demo-01"), "fraude", T0.plusSeconds(5));

    private final List<Caso> todos = List.of(
            medioNovo, aprovado, empateB, alto, recusado, escaladoBaixo, medioAntigo, empateA);

    @Test
    void escaladosPrimeiroDepoisMaiorScoreDepoisMaisAntigoDepoisId() {
        assertThat(Fila.ordenar(todos)).containsExactly(escaladoBaixo, alto, medioAntigo, medioNovo, empateA, empateB);
    }

    @Test
    void casoConcluidoSaiDaFila() {
        assertThat(Fila.ordenar(todos)).doesNotContain(aprovado, recusado);
        assertThat(Fila.ordenar(List.of(aprovado, recusado))).isEmpty();
    }

    @Test
    void ordemNaoDependeDaOrdemDeEntrada() {
        List<Caso> referencia = Fila.ordenar(todos);
        Random aleatorio = new Random(7);

        for (int i = 0; i < 30; i++) {
            List<Caso> embaralhados = new ArrayList<>(todos);
            Collections.shuffle(embaralhados, aleatorio);
            assertThat(Fila.ordenar(embaralhados)).isEqualTo(referencia);
        }
    }
}
