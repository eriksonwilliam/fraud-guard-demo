package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.historico;
import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class VelocidadeTest {

    private final Velocidade regra = new Velocidade("R02", true, 2, Duration.ofMinutes(10));
    private final Transacao atual = transacao("atual", T0);

    @Test
    void contaSoOQueEstaNaJanelaFechadaAntesDaTransacao() {
        // Na janela: exatamente 10 min antes. Fora: 1 s antes disso, a posterior e a própria transação.
        var historico = historico(
                transacao("no-limite", T0.minus(Duration.ofMinutes(10))),
                transacao("antiga", T0.minus(Duration.ofMinutes(10)).minusSeconds(1)),
                transacao("posterior", T0.plusSeconds(60)),
                atual);

        assertThat(regra.avaliar(atual, historico)).isEmpty();
    }

    @Test
    void passarDoMaximoContandoATransacaoAtualAciona() {
        var historico = historico(
                transacao("a", T0.minus(Duration.ofMinutes(10))),
                transacao("b", T0.minus(Duration.ofMinutes(5))));

        assertThat(regra.avaliar(atual, historico))
                .contains(new RegraAcionada("R02", "Muitas transações em pouco tempo", "3 transações em PT10M (máximo 2)"));
    }

    @Test
    void primeiraTransacaoDaContaNuncaAcionaComMaximoUm() {
        assertThat(new Velocidade("R02", true, 1, Duration.ofMinutes(1)).avaliar(atual, semHistorico())).isEmpty();
    }

    @Test
    void parametrosInvalidos() {
        assertThatThrownBy(() -> new Velocidade("R02", true, 0, Duration.ofMinutes(1)))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R02: maximoNaJanela deve ser ao menos 1");
        assertThatThrownBy(() -> new Velocidade("R02", true, 1, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R02: janela é obrigatório");
        assertThatThrownBy(() -> new Velocidade("R02", true, 1, Duration.ZERO))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R02: janela deve ser positiva");
        assertThatThrownBy(() -> new Velocidade(null, true, 1, Duration.ofMinutes(1)))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra é obrigatório");
    }
}
