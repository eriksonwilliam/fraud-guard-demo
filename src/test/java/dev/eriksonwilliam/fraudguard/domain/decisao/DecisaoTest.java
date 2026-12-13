package dev.eriksonwilliam.fraudguard.domain.decisao;

import static dev.eriksonwilliam.fraudguard.Exemplos.FAIXAS;
import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.modelo;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.regras.Resultado;
import dev.eriksonwilliam.fraudguard.domain.score.CalculadoraDeScore;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.domain.score.Score;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class DecisaoTest {

    private final ModeloDeScore modelo = new ModeloDeScore(4, new TreeMap<>(Map.of("R01", 35, "R04", 20)),
            FAIXAS);
    private final Avaliacao avaliacao = new Avaliacao(transacao("tx-1", T0), 2, List.of(
            new RegraAcionada("R01", "Valor acima do limite", "e1"),
            new RegraAcionada("R04", "País fora do habitual da conta", "e4")));

    @Test
    void tomarCalculaOScoreERegistraAsDuasVersoes() {
        Decisao decisao = Decisao.tomar(avaliacao, modelo);

        assertThat(decisao.avaliacao()).isEqualTo(avaliacao);
        assertThat(decisao.versaoDoModeloDeScore()).isEqualTo(4);
        assertThat(decisao.score().valor()).isEqualTo(55);
        assertThat(decisao.score().faixa()).isEqualTo(Faixa.MEDIO);
    }

    @Test
    void eventoCarregaIdentificadoresVersoesEDesfecho() {
        TransacaoAvaliada evento = TransacaoAvaliada.de(Decisao.tomar(avaliacao, modelo));

        assertThat(evento).isEqualTo(new TransacaoAvaliada(
                "tx-1", "conta-teste", 2, 4, Resultado.COM_ALERTA, 55, Faixa.MEDIO, List.of("R01", "R04")));
    }

    @Test
    void scoreQueNaoCorrespondeAsRegrasAcionadasERecusado() {
        Score deOutraAvaliacao = CalculadoraDeScore.calcular(
                List.of(new RegraAcionada("R01", "Valor acima do limite", "e1")), modelo);

        recusa(() -> new Decisao(avaliacao, 4, deOutraAvaliacao),
                "o score da transação tx-1 não corresponde às regras acionadas");
    }

    @Test
    void camposObrigatorios() {
        Score score = CalculadoraDeScore.calcular(avaliacao.acionadas(), modelo);

        recusa(() -> new Decisao(null, 1, score), "avaliação da decisão é obrigatório");
        recusa(() -> new Decisao(avaliacao, 0, score), "versão do modelo de score da decisão deve ser ao menos 1");
        recusa(() -> new Decisao(avaliacao, 1, null), "score da decisão é obrigatório");
        recusa(() -> Decisao.tomar(null, modelo), "avaliação é obrigatório");
        recusa(() -> Decisao.tomar(avaliacao, null), "modelo de score é obrigatório");
    }

    @Test
    void semRegraAcionadaScoreZero() {
        Decisao decisao = Decisao.tomar(new Avaliacao(transacao("tx-2", T0), 1, List.of()), modelo(Map.of("R01", 1)));

        assertThat(decisao.score().valor()).isZero();
        assertThat(decisao.avaliacao().resultado()).isEqualTo(Resultado.SEM_ALERTA);
    }

    private static void recusa(ThrowingCallable chamada, String mensagem) {
        assertThatThrownBy(chamada).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }
}
