package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.historico;
import static dev.eriksonwilliam.fraudguard.Exemplos.noPais;
import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import org.junit.jupiter.api.Test;

class PaisForaDoHabitualTest {

    private final PaisForaDoHabitual regra = new PaisForaDoHabitual("R04", true);

    @Test
    void contaSemHistoricoNaoAciona() {
        assertThat(regra.avaliar(noPais("tx", "US", T0), semHistorico())).isEmpty();
    }

    @Test
    void transacaoPosteriorNaoContaComoHabito() {
        var historico = historico(noPais("depois", "BR", T0.plusSeconds(1)));

        assertThat(regra.avaliar(noPais("tx", "US", T0), historico)).isEmpty();
    }

    @Test
    void paisJaUsadoNaoAciona() {
        var historico = historico(noPais("a", "BR", T0.minusSeconds(60)), noPais("b", "PT", T0.minusSeconds(30)));

        assertThat(regra.avaliar(noPais("tx", "PT", T0), historico)).isEmpty();
    }

    @Test
    void paisNovoAcionaComOsHabituaisEmOrdem() {
        var historico = historico(noPais("a", "PT", T0.minusSeconds(60)), noPais("b", "BR", T0.minusSeconds(30)));

        assertThat(regra.avaliar(noPais("tx", "AR", T0), historico))
                .contains(new RegraAcionada("R04", "País fora do habitual da conta", "AR; habituais: BR, PT"));
    }

    @Test
    void idObrigatorio() {
        assertThatThrownBy(() -> new PaisForaDoHabitual("", true))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra é obrigatório");
    }
}
