package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import org.junit.jupiter.api.Test;

class ValorAcimaDoLimiteTest {

    private final ValorAcimaDoLimite regra = new ValorAcimaDoLimite("R01", true, 500_000);

    @Test
    void valorIgualAoLimiteNaoAciona() {
        assertThat(regra.avaliar(transacao("tx", 500_000, "mercado", "BR", T0), semHistorico())).isEmpty();
        assertThat(regra.avaliar(transacao("tx", 499_999, "mercado", "BR", T0), semHistorico())).isEmpty();
    }

    @Test
    void umCentavoAcimaDoLimiteAcionaComOsValoresNaEvidencia() {
        assertThat(regra.avaliar(transacao("tx", 500_001, "mercado", "BR", T0), semHistorico()))
                .contains(new RegraAcionada("R01", "Valor acima do limite", "R$ 5.000,01 > limite de R$ 5.000,00"));
    }

    @Test
    void limitePrecisaSerPositivoEIdObrigatorio() {
        assertThatThrownBy(() -> new ValorAcimaDoLimite("R01", true, 0))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R01: limiteEmCentavos deve ser positivo");
        assertThatThrownBy(() -> new ValorAcimaDoLimite("", true, 1))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra é obrigatório");
    }
}
