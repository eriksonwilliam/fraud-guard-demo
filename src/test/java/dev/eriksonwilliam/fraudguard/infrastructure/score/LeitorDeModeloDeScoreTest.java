package dev.eriksonwilliam.fraudguard.infrastructure.score;

import static dev.eriksonwilliam.fraudguard.Exemplos.FAIXAS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.PaisForaDoHabitual;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LeitorDeModeloDeScoreTest {

    private final LeitorDeModeloDeScore leitor = new LeitorDeModeloDeScore("score");
    private final CatalogoDeRegras regrasV1 = () -> new LeitorDeConjuntoDeRegras("regras").ler(1);

    @Test
    void leAVersaoPublicadaComPesosEFaixas() {
        ModeloDeScore v1 = leitor.ler(1);

        assertThat(v1.versao()).isEqualTo(1);
        assertThat(v1.pesos()).containsExactly(
                Map.entry("R01-valor-acima-do-limite", 35),
                Map.entry("R02-velocidade", 25),
                Map.entry("R03-horario-atipico", 10),
                Map.entry("R04-pais-fora-do-habitual", 20),
                Map.entry("R05-categoria-de-risco", 10));
        assertThat(v1.faixas()).isEqualTo(FAIXAS);
    }

    @Test
    void catalogoCarregaEConfereContraAsRegrasEmVigor() {
        assertThat(new CatalogoDeScoreEmArquivo(leitor, 1, regrasV1).ativo()).isEqualTo(leitor.ler(1));
    }

    @Test
    void modeloIncompativelComAsRegrasImpedeASubida() {
        CatalogoDeRegras outrasRegras = () -> new ConjuntoDeRegras(1, List.of(new PaisForaDoHabitual("R99", true)));

        assertThatThrownBy(() -> new CatalogoDeScoreEmArquivo(leitor, 1, outrasRegras))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("regra ativa R99 da versão 1 sem peso no modelo de score v1");
    }

    @Test
    void versaoInexistenteImpedeASubida() {
        assertThatThrownBy(() -> new CatalogoDeScoreEmArquivo(leitor, 42, regrasV1))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("modelo de score v42 não encontrado em score/modelo-v42.json");
    }

    @Test
    void pastaObrigatoria() {
        assertThatThrownBy(() -> new LeitorDeModeloDeScore(""))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("pasta do modelo de score é obrigatório");
    }

    @Test
    void jsonMalformadoFaixaDesconhecidaOuPropriedadeDesconhecida() {
        recusa("[", "modelo de score v1 ilegível: ");
        recusa(arquivo("{\"R01\": 10}", "[{\"faixa\": \"ALTISSIMO\", \"minimo\": 0, \"maximo\": 100}]"),
                "modelo de score v1 ilegível: ");
        recusa("{\"versao\": 1, \"pesos\": {}, \"faixas\": [], \"teto\": 100}", "modelo de score v1 ilegível: ");
    }

    @Test
    void versaoDoArquivoPrecisaBaterComAVersaoPedida() {
        recusa("{\"pesos\": {}, \"faixas\": []}", "versão no arquivo do modelo de score v1 é obrigatório");
        recusa("{\"versao\": 3, \"pesos\": {}, \"faixas\": []}", "o arquivo do modelo de score v1 declara a versão 3");
    }

    @Test
    void camposObrigatorios() {
        recusa("{\"versao\": 1, \"faixas\": []}", "pesos do modelo de score v1 é obrigatório");
        recusa("{\"versao\": 1, \"pesos\": {\"R01\": 10}}", "faixas do modelo de score v1 é obrigatório");
        recusa(arquivo("{\"R01\": 10}", "[null]"), "faixa no arquivo é obrigatório");
        recusa(arquivo("{\"R01\": 10}", "[{\"minimo\": 0, \"maximo\": 100}]"), "nome da faixa é obrigatório");
        recusa(arquivo("{\"R01\": 10}", "[{\"faixa\": \"BAIXO\", \"maximo\": 100}]"), "faixa BAIXO: minimo é obrigatório");
        recusa(arquivo("{\"R01\": 10}", "[{\"faixa\": \"BAIXO\", \"minimo\": 0}]"), "faixa BAIXO: maximo é obrigatório");
    }

    @Test
    void validacaoDoDominioValeParaOArquivo() {
        recusa(arquivo("{\"R01\": 70, \"R02\": 40}", "[{\"faixa\": \"BAIXO\", \"minimo\": 0, \"maximo\": 100}]"),
                "os pesos do modelo de score v1 somam 110, acima de 100");
    }

    @Test
    void modeloValidoDeTexto() {
        ModeloDeScore modelo = LeitorDeModeloDeScore.interpretar(
                arquivo("{\"R01\": 10}", "[{\"faixa\": \"ALTO\", \"minimo\": 0, \"maximo\": 100}]"), 1);

        assertThat(modelo.pesos()).containsExactly(Map.entry("R01", 10));
    }

    private static String arquivo(String pesos, String faixas) {
        return "{\"versao\": 1, \"pesos\": " + pesos + ", \"faixas\": " + faixas + "}";
    }

    private static void recusa(String json, String inicioDaMensagem) {
        assertThatThrownBy(() -> LeitorDeModeloDeScore.interpretar(json, 1))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessageStartingWith(inicioDaMensagem);
    }
}
