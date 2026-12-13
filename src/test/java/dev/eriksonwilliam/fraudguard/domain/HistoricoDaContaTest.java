package dev.eriksonwilliam.fraudguard.domain;

import static dev.eriksonwilliam.fraudguard.Exemplos.CONTA;
import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.historico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HistoricoDaContaTest {

    @Test
    void anterioresExcluemAPropriaTransacaoEAsPosteriores() {
        Transacao atual = transacao("atual", T0);
        Transacao antes = transacao("antes", T0.minusSeconds(60));
        Transacao simultanea = transacao("simultanea", T0);
        Transacao depois = transacao("depois", T0.plusSeconds(1));

        assertThat(historico(antes, atual, simultanea, depois).anterioresA(atual)).containsExactly(antes, simultanea);
    }

    @Test
    void vazioNaoTemTransacoes() {
        assertThat(HistoricoDaConta.vazio(CONTA).transacoes()).isEmpty();
    }

    @Test
    void guardaCopiaImutavel() {
        List<Transacao> original = new ArrayList<>(List.of(transacao("tx-1", T0)));
        HistoricoDaConta historico = new HistoricoDaConta(CONTA, original);
        original.clear();

        assertThat(historico.transacoes()).hasSize(1);
        assertThatThrownBy(() -> historico.transacoes().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void contaEListaSaoObrigatorias() {
        assertThatThrownBy(() -> new HistoricoDaConta(" ", List.of()))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("conta do histórico é obrigatório");
        assertThatThrownBy(() -> new HistoricoDaConta(CONTA, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transações do histórico é obrigatório");
        assertThatThrownBy(() -> new HistoricoDaConta(CONTA, Arrays.asList((Transacao) null)))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("transação do histórico da conta conta-teste é obrigatório");
    }

    @Test
    void recusaTransacaoDeOutraConta() {
        Transacao deOutra = new Transacao("tx-x", "outra-conta", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET,
                "mercado", "BR", T0);

        assertThatThrownBy(() -> new HistoricoDaConta(CONTA, List.of(deOutra)))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("transação tx-x não pertence à conta conta-teste");
    }
}
