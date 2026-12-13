package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvaliacaoTest {

    private final Transacao transacao = transacao("tx-1", T0);
    private final RegraAcionada acionada = new RegraAcionada("R01", "motivo", "evidência");

    @Test
    void camposObrigatorios() {
        assertThatThrownBy(() -> new Avaliacao(null, 1, List.of()))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transação avaliada é obrigatório");
        assertThatThrownBy(() -> new Avaliacao(transacao, 0, List.of()))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("versão das regras da avaliação deve ser ao menos 1");
        assertThatThrownBy(() -> new Avaliacao(transacao, 1, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regras acionadas é obrigatório");
    }

    @Test
    void regraAcionadaExigeIdMotivoEEvidencia() {
        assertThatThrownBy(() -> new RegraAcionada(" ", "m", "e"))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra acionada é obrigatório");
        assertThatThrownBy(() -> new RegraAcionada("R01", "", "e"))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("motivo da regra R01 é obrigatório");
        assertThatThrownBy(() -> new RegraAcionada("R01", "m", null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("evidência da regra R01 é obrigatório");
    }

    @Test
    void eventoCarregaIdentificadoresEDesfecho() {
        TransacaoAvaliada evento = TransacaoAvaliada.de(new Avaliacao(transacao, 2, List.of(acionada)));

        assertThat(evento).isEqualTo(
                new TransacaoAvaliada("tx-1", "conta-teste", 2, Resultado.COM_ALERTA, List.of("R01")));
    }
}
