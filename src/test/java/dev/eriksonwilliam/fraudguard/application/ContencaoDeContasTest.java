package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.contencao.AcaoDeContencao;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.contencao.RegistroDeContencao;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeContencoesEmMemoria;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Casos de uso da contenção sobre o adapter em memória. As corridas são
 * reproduzidas sem threads, como na revisão: o repositório de teste roda a
 * ação concorrente entre a leitura e a gravação.
 */
class ContencaoDeContasTest {

    /** Repositório que roda, uma vez, uma ação concorrente logo antes da próxima escrita. */
    static final class RepositorioQueIntercala implements RepositorioDeContencoes {
        private final RepositorioDeContencoesEmMemoria guardadas = new RepositorioDeContencoesEmMemoria();
        private Runnable antesDaProximaEscrita;

        void intercalar(Runnable concorrente) {
            antesDaProximaEscrita = concorrente;
        }

        private void rodarConcorrente() {
            Runnable concorrente = antesDaProximaEscrita;
            antesDaProximaEscrita = null;
            if (concorrente != null) {
                concorrente.run();
            }
        }

        @Override
        public boolean criarSeAusente(Contencao nova) {
            rodarConcorrente();
            return guardadas.criarSeAusente(nova);
        }

        @Override
        public boolean substituir(Contencao lida, Contencao nova) {
            rodarConcorrente();
            return guardadas.substituir(lida, nova);
        }

        @Override
        public Optional<Contencao> daConta(String contaId) {
            return guardadas.daConta(contaId);
        }

        @Override
        public List<Contencao> todas() {
            return guardadas.todas();
        }
    }

    static final Usuario ADMIN = admin("admin-demo-01");

    private final RepositorioQueIntercala contencoes = new RepositorioQueIntercala();
    private final TelemetriaGravada telemetria = new TelemetriaGravada();
    private final ConterConta conter = new ConterConta(contencoes, new RevisaoHumanaTest.RelogioQueAvanca(), telemetria);
    private final ConsultarContencoes consulta = new ConsultarContencoes(contencoes);

    @Test
    void aplicarEReverterComInstanteDoRelogio() {
        Contencao aplicada = conter.aplicar("conta-1", ADMIN, "rajada suspeita");
        assertThat(consulta.contida("conta-1")).isTrue();
        assertThat(consulta.contida("conta-2")).isFalse();

        Contencao revertida = conter.reverter("conta-1", ADMIN, "titular confirmou");
        Contencao reaplicada = conter.aplicar("conta-1", ADMIN, "nova suspeita");

        assertThat(aplicada.trilha().getFirst().em()).isEqualTo(T0.plusSeconds(60));
        assertThat(revertida.ativa()).isFalse();
        assertThat(reaplicada.trilha()).extracting(RegistroDeContencao::acao)
                .containsExactly(AcaoDeContencao.APLICAR, AcaoDeContencao.REVERTER, AcaoDeContencao.APLICAR);
        assertThat(consulta.todas()).containsExactly(reaplicada);
        assertThat(telemetria.avisos()).containsExactly(
                "contencao conta-1 APLICAR", "contencao conta-1 REVERTER", "contencao conta-1 APLICAR");
    }

    @Test
    void erros() {
        assertThatThrownBy(() -> conter.reverter("conta-nunca", ADMIN, "j"))
                .isInstanceOf(NaoEncontrado.class).hasMessage("conta conta-nunca nunca foi contida");
        assertThatThrownBy(() -> conter.aplicar(" ", ADMIN, "j"))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("conta é obrigatório");
        assertThatThrownBy(() -> conter.reverter(null, ADMIN, "j"))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("conta é obrigatório");
        assertThatThrownBy(() -> conter.aplicar("conta-1", revisor("revisor-demo-01"), "j"))
                .isInstanceOf(ErroDeAutorizacao.class);
        assertThat(consulta.todas()).isEmpty();
        assertThat(telemetria.avisos()).isEmpty();
    }

    @Test
    void primeiraAplicacaoQuePerdeACorridaEConflito() {
        contencoes.intercalar(() -> conter.aplicar("conta-1", ADMIN, "primeiro"));

        assertThatThrownBy(() -> conter.aplicar("conta-1", ADMIN, "segundo"))
                .isInstanceOf(ErroDeConflito.class)
                .hasMessage("contenção da conta conta-1 foi alterada por outra ação enquanto esta era decidida");

        assertThat(consulta.todas()).singleElement().satisfies(contencao ->
                assertThat(contencao.trilha()).extracting(RegistroDeContencao::justificativa).containsExactly("primeiro"));
        assertThat(telemetria.avisos()).containsExactly("contencao conta-1 APLICAR");
    }

    @Test
    void reversaoQuePerdeACorridaEConflitoENaoGravaNada() {
        conter.aplicar("conta-1", ADMIN, "suspeita");
        contencoes.intercalar(() -> conter.reverter("conta-1", ADMIN, "primeiro"));

        assertThatThrownBy(() -> conter.reverter("conta-1", ADMIN, "segundo")).isInstanceOf(ErroDeConflito.class);

        assertThat(consulta.todas().getFirst().trilha()).extracting(RegistroDeContencao::justificativa)
                .containsExactly("suspeita", "primeiro");
        assertThat(telemetria.avisos()).containsExactly("contencao conta-1 APLICAR", "contencao conta-1 REVERTER");
    }
}
