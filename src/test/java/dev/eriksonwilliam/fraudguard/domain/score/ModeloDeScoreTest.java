package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.Exemplos.FAIXAS;
import static dev.eriksonwilliam.fraudguard.Exemplos.modelo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.PaisForaDoHabitual;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ModeloDeScoreTest {

    @Test
    void faixaDeCadaLimite() {
        ModeloDeScore modelo = modelo(Map.of("R01", 10));

        assertThat(modelo.faixaDe(0)).isEqualTo(Faixa.BAIXO);
        assertThat(modelo.faixaDe(29)).isEqualTo(Faixa.BAIXO);
        assertThat(modelo.faixaDe(30)).isEqualTo(Faixa.MEDIO);
        assertThat(modelo.faixaDe(59)).isEqualTo(Faixa.MEDIO);
        assertThat(modelo.faixaDe(60)).isEqualTo(Faixa.ALTO);
        assertThat(modelo.faixaDe(100)).isEqualTo(Faixa.ALTO);
    }

    @Test
    void scoreForaDaEscalaNaoTemFaixa() {
        ModeloDeScore modelo = modelo(Map.of("R01", 10));

        recusa(() -> modelo.faixaDe(-1), "score fora de 0 a 100: -1");
        recusa(() -> modelo.faixaDe(101), "score fora de 0 a 100: 101");
    }

    @Test
    void pesosFicamOrdenadosEImutaveis() {
        TreeMap<String, Integer> pesos = new TreeMap<>(Map.of("R02", 5, "R01", 10));
        ModeloDeScore modelo = new ModeloDeScore(1, pesos, FAIXAS);
        pesos.put("R03", 1);

        assertThat(modelo.pesos()).containsExactly(Map.entry("R01", 10), Map.entry("R02", 5));
        assertThatThrownBy(() -> modelo.pesos().put("R09", 1)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void pesosSomandoExatamenteCemSaoAceitos() {
        assertThat(modelo(Map.of("R01", 60, "R02", 40)).pesos()).hasSize(2);
    }

    @Test
    void versaoEPesosInvalidos() {
        recusa(() -> new ModeloDeScore(0, new TreeMap<>(Map.of("R01", 1)), FAIXAS),
                "versão do modelo de score deve ser ao menos 1");
        recusa(() -> new ModeloDeScore(1, null, FAIXAS), "pesos do modelo de score v1 é obrigatório");
        recusa(() -> new ModeloDeScore(1, new TreeMap<>(), FAIXAS), "o modelo de score v1 não tem pesos");
        recusa(() -> modelo(Map.of(" ", 1)), "id de regra no modelo de score v1 é obrigatório");
        Map<String, Integer> semValor = new HashMap<>();
        semValor.put("R01", null);
        recusa(() -> modelo(semValor), "peso da regra R01 é obrigatório");
        recusa(() -> modelo(Map.of("R01", 0)), "peso da regra R01 deve ser ao menos 1");
        recusa(() -> modelo(Map.of("R01", 60, "R02", 41)), "os pesos do modelo de score v1 somam 101, acima de 100");
    }

    @Test
    void faixasPrecisamCobrirDeZeroACemEmOrdemSemRepetir() {
        recusa(() -> comFaixas(null), "faixas do modelo de score v1 é obrigatório");
        recusa(() -> comFaixas(List.of()), "o modelo de score v1 não tem faixas");
        recusa(() -> comFaixas(Arrays.asList(new FaixaDeRisco(Faixa.BAIXO, 0, 100), null)),
                "faixa do modelo de score v1 é obrigatório");
        recusa(() -> comFaixas(List.of(new FaixaDeRisco(Faixa.BAIXO, 0, 29), new FaixaDeRisco(Faixa.BAIXO, 30, 100))),
                "faixa BAIXO repetida no modelo de score v1");
        recusa(() -> comFaixas(List.of(new FaixaDeRisco(Faixa.BAIXO, 1, 100))),
                "a faixa BAIXO do modelo de score v1 deveria começar em 0, começa em 1");
        recusa(() -> comFaixas(List.of(new FaixaDeRisco(Faixa.BAIXO, 0, 29), new FaixaDeRisco(Faixa.ALTO, 31, 100))),
                "a faixa ALTO do modelo de score v1 deveria começar em 30, começa em 31");
        recusa(() -> comFaixas(List.of(new FaixaDeRisco(Faixa.BAIXO, 0, 29), new FaixaDeRisco(Faixa.ALTO, 30, 99))),
                "as faixas do modelo de score v1 terminam em 99, não em 100");
    }

    @Test
    void faixaUnicaCobrindoTudoEValida() {
        assertThat(comFaixas(List.of(new FaixaDeRisco(Faixa.BAIXO, 0, 100))).faixaDe(100)).isEqualTo(Faixa.BAIXO);
    }

    @Test
    void validaContraORegrasComQueVaiTrabalhar() {
        ConjuntoDeRegras conjunto = new ConjuntoDeRegras(3, List.of(
                new PaisForaDoHabitual("R04", true), new PaisForaDoHabitual("R09", false)));

        modelo(Map.of("R04", 20)).validarContra(conjunto);
        modelo(Map.of("R04", 20, "R09", 5)).validarContra(conjunto);
        recusa(() -> modelo(Map.of("R09", 5)).validarContra(conjunto),
                "regra ativa R04 da versão 3 sem peso no modelo de score v1");
        recusa(() -> modelo(Map.of("R04", 20, "R77", 5)).validarContra(conjunto),
                "o modelo de score v1 tem peso para a regra R77, que não existe na versão 3 das regras");
    }

    @Test
    void faixaDeRiscoValidaOIntervalo() {
        recusa(() -> new FaixaDeRisco(null, 0, 1), "faixa de risco é obrigatório");
        recusa(() -> new FaixaDeRisco(Faixa.BAIXO, -1, 1), "faixa BAIXO: intervalo [-1, 1] fora de 0 a 100 ou invertido");
        recusa(() -> new FaixaDeRisco(Faixa.BAIXO, 0, 101), "faixa BAIXO: intervalo [0, 101] fora de 0 a 100 ou invertido");
        recusa(() -> new FaixaDeRisco(Faixa.BAIXO, 10, 5), "faixa BAIXO: intervalo [10, 5] fora de 0 a 100 ou invertido");
        assertThat(new FaixaDeRisco(Faixa.MEDIO, 7, 7).contem(7)).isTrue();
    }

    @Test
    void rotuloDaFaixaTemAcento() {
        assertThat(Faixa.MEDIO.rotulo()).isEqualTo("MÉDIO");
        assertThat(Faixa.BAIXO.rotulo()).isEqualTo("BAIXO");
        assertThat(Faixa.ALTO.rotulo()).isEqualTo("ALTO");
    }

    private static ModeloDeScore comFaixas(List<FaixaDeRisco> faixas) {
        return new ModeloDeScore(1, new TreeMap<>(Map.of("R01", 1)), faixas);
    }

    private static void recusa(ThrowingCallable chamada, String mensagem) {
        assertThatThrownBy(chamada).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }
}
