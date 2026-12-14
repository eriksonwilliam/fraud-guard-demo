package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import java.time.Duration;
import java.time.Instant;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** O balde de fichas com relógio controlado: rajada, reposição, espera e independência entre clientes. */
class LimitarTaxaTest {

    private Instant agora = T0;
    private final LimitarTaxa limitar = new LimitarTaxa(() -> agora, 3, 3);

    @Test
    void permiteARajadaEBarraARequisicaoSeguinteComAEspera() {
        for (int vez = 0; vez < 3; vez++) {
            limitar.registrar("10.0.0.1");
        }

        assertThat(excedido(() -> limitar.registrar("10.0.0.1")).segundosParaTentarDeNovo()).isEqualTo(20);
        avancar(Duration.ofSeconds(19));
        assertThat(excedido(() -> limitar.registrar("10.0.0.1")).segundosParaTentarDeNovo()).isEqualTo(1);
        avancar(Duration.ofMillis(999));
        assertThat(excedido(() -> limitar.registrar("10.0.0.1")).segundosParaTentarDeNovo()).isEqualTo(1);
        avancar(Duration.ofMillis(1));
        assertThatCode(() -> limitar.registrar("10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void requisicaoBarradaNaoConsome() {
        for (int vez = 0; vez < 3; vez++) {
            limitar.registrar("10.0.0.1");
        }
        for (int vez = 0; vez < 10; vez++) {
            excedido(() -> limitar.registrar("10.0.0.1"));
        }

        avancar(Duration.ofSeconds(20));

        assertThatCode(() -> limitar.registrar("10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void clientesTemBaldesSeparadosEOBaldeEncheDeNovo() {
        for (int vez = 0; vez < 3; vez++) {
            limitar.registrar("10.0.0.1");
        }
        assertThatCode(() -> limitar.registrar("10.0.0.2")).doesNotThrowAnyException();

        avancar(Duration.ofMinutes(1));

        for (int vez = 0; vez < 3; vez++) {
            limitar.registrar("10.0.0.1");
        }
        excedido(() -> limitar.registrar("10.0.0.1"));
    }

    @Test
    void capacidadeEReposicaoPrecisamSerPositivas() {
        assertThatThrownBy(() -> new LimitarTaxa(() -> agora, 0, 1))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("capacidade do limite de taxa deve ser positiva");
        assertThatThrownBy(() -> new LimitarTaxa(() -> agora, 1, 0))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("reposição do limite de taxa deve ser positiva");
    }

    @Test
    void capacidadeUmAceitaUmaPorIntervalo() {
        LimitarTaxa umPorMinuto = new LimitarTaxa(() -> agora, 1, 1);
        umPorMinuto.registrar("10.0.0.1");

        LimiteExcedido excedido = excedido(() -> umPorMinuto.registrar("10.0.0.1"));

        assertThat(excedido.segundosParaTentarDeNovo()).isEqualTo(60);
        assertThat(excedido).hasMessage("limite de requisições excedido; tente de novo em 60 s");
    }

    private void avancar(Duration quanto) {
        agora = agora.plus(quanto);
    }

    private static LimiteExcedido excedido(ThrowingCallable chamada) {
        try {
            chamada.call();
        } catch (LimiteExcedido excedido) {
            return excedido;
        } catch (Throwable outro) {
            throw new AssertionError("esperava LimiteExcedido", outro);
        }
        throw new AssertionError("esperava LimiteExcedido, mas a requisição passou");
    }
}
