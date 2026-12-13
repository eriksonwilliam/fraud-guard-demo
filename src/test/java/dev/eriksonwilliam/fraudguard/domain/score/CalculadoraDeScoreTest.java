package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.Exemplos.modelo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CalculadoraDeScoreTest {

    /** Pesos escolhidos para que combinações caiam exatamente em 29, 30, 59 e 60. */
    private static final ModeloDeScore LIMITES = modelo(Map.of("A", 29, "B", 1, "C", 30, "D", 40));

    private static final ModeloDeScore CINCO = modelo(Map.of("R1", 30, "R2", 25, "R3", 20, "R4", 15, "R5", 10));

    @Test
    void semRegraAcionadaScoreZeroEBaixo() {
        Score score = CalculadoraDeScore.calcular(List.of(), LIMITES);

        assertThat(score.valor()).isZero();
        assertThat(score.faixa()).isEqualTo(Faixa.BAIXO);
        assertThat(score.contribuicoes()).isEmpty();
        assertThat(score.explicacao()).isEqualTo("Risco BAIXO (0/100). Nenhuma regra acionada.");
    }

    @Test
    void faixaMudaExatamenteNosLimites() {
        assertThat(faixa("A")).isEqualTo(Faixa.BAIXO);
        assertThat(faixa("A", "B")).isEqualTo(Faixa.MEDIO);
        assertThat(faixa("A", "C")).isEqualTo(Faixa.MEDIO);
        assertThat(faixa("A", "B", "C")).isEqualTo(Faixa.ALTO);
        assertThat(CalculadoraDeScore.calcular(acionadas("A", "B", "C", "D"), LIMITES).valor()).isEqualTo(100);
    }

    @Test
    void contribuicoesSaoOsPesosDaMaiorParaAMenorEmpateEmOrdemDeId() {
        ModeloDeScore empate = modelo(Map.of("Z", 10, "M", 10, "A", 5));

        Score score = CalculadoraDeScore.calcular(acionadas("A", "Z", "M"), empate);

        assertThat(score.contribuicoes()).containsExactly(
                new Contribuicao("M", "motivo M", 10),
                new Contribuicao("Z", "motivo Z", 10),
                new Contribuicao("A", "motivo A", 5));
        assertThat(score.valor()).isEqualTo(25);
    }

    @Test
    void explicacaoCitaAteTresMotivos() {
        assertThat(CalculadoraDeScore.calcular(acionadas("R3", "R1", "R2"), CINCO).explicacao())
                .isEqualTo("Risco ALTO (75/100). Principais motivos: motivo R1 (+30), motivo R2 (+25), motivo R3 (+20).");
    }

    @Test
    void explicacaoSomaOsMotivosAlemDosTresPrincipais() {
        assertThat(CalculadoraDeScore.calcular(acionadas("R1", "R2", "R3", "R4"), CINCO).explicacao())
                .endsWith("motivo R3 (+20). Mais 1 motivo somando +15.");
        assertThat(CalculadoraDeScore.calcular(acionadas("R1", "R2", "R3", "R4", "R5"), CINCO).explicacao())
                .isEqualTo("Risco ALTO (100/100). Principais motivos: motivo R1 (+30), motivo R2 (+25), motivo R3 (+20)."
                        + " Mais 2 motivos somando +25.");
    }

    @Test
    void explicacaoUsaORotuloComAcento() {
        assertThat(CalculadoraDeScore.calcular(acionadas("R1"), CINCO).explicacao())
                .isEqualTo("Risco MÉDIO (30/100). Principais motivos: motivo R1 (+30).");
    }

    @Test
    void ordemDasRegrasAcionadasNaoAlteraOScoreNemAExplicacao() {
        List<RegraAcionada> todas = acionadas("R1", "R2", "R3", "R4", "R5");
        Score referencia = CalculadoraDeScore.calcular(todas, CINCO);
        Random aleatorio = new Random(42);

        for (int i = 0; i < 20; i++) {
            List<RegraAcionada> embaralhadas = new ArrayList<>(todas);
            Collections.shuffle(embaralhadas, aleatorio);
            assertThat(CalculadoraDeScore.calcular(embaralhadas, CINCO)).isEqualTo(referencia);
        }
    }

    @Test
    void regraAcionadaSemPesoEErro() {
        recusa(() -> CalculadoraDeScore.calcular(acionadas("X"), CINCO), "regra X acionada sem peso no modelo de score v1");
    }

    @Test
    void entradasObrigatorias() {
        recusa(() -> CalculadoraDeScore.calcular(null, CINCO), "regras acionadas é obrigatório");
        recusa(() -> CalculadoraDeScore.calcular(List.of(), null), "modelo de score é obrigatório");
    }

    @Test
    void scoreSoExisteSeForASomaDasContribuicoes() {
        Contribuicao dez = new Contribuicao("R1", "m", 10);

        recusa(() -> new Score(11, Faixa.BAIXO, List.of(dez), "x"), "score 11 diferente da soma das contribuições, 10");
        recusa(() -> new Score(101, Faixa.ALTO, List.of(new Contribuicao("R1", "m", 101)), "x"), "score acima de 100: 101");
        recusa(() -> new Score(10, null, List.of(dez), "x"), "faixa do score é obrigatório");
        recusa(() -> new Score(0, Faixa.BAIXO, null, "x"), "contribuições do score é obrigatório");
        recusa(() -> new Score(10, Faixa.BAIXO, List.of(dez), " "), "explicação do score é obrigatório");
    }

    @Test
    void contribuicaoValida() {
        recusa(() -> new Contribuicao("", "m", 1), "id da regra da contribuição é obrigatório");
        recusa(() -> new Contribuicao("R1", null, 1), "motivo da contribuição da regra R1 é obrigatório");
        recusa(() -> new Contribuicao("R1", "m", 0), "contribuição da regra R1 deve ser ao menos 1 ponto");
    }

    private static Faixa faixa(String... ids) {
        return CalculadoraDeScore.calcular(acionadas(ids), LIMITES).faixa();
    }

    private static List<RegraAcionada> acionadas(String... ids) {
        return Arrays.stream(ids).map(id -> new RegraAcionada(id, "motivo " + id, "evidência " + id)).toList();
    }

    private static void recusa(ThrowingCallable chamada, String mensagem) {
        assertThatThrownBy(chamada).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }
}
