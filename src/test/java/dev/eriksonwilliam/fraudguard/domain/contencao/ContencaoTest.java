package dev.eriksonwilliam.fraudguard.domain.contencao;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.analista;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContencaoTest {

    static final Usuario ADMIN = admin("admin-demo-01");
    static final Instant T1 = T0.plusSeconds(60);
    static final Instant T2 = T0.plusSeconds(120);

    private final Contencao aplicada = Contencao.aplicarEm("conta-1", ADMIN, "rajada suspeita", T0);

    @Test
    void aplicarReverterEAplicarDeNovoContinuamAMesmaTrilha() {
        Contencao revertida = aplicada.reverter(ADMIN, "titular confirmou", T1);
        Contencao reaplicada = revertida.aplicar(ADMIN, "nova suspeita", T2);

        assertThat(aplicada.ativa()).isTrue();
        assertThat(revertida.ativa()).isFalse();
        assertThat(reaplicada.ativa()).isTrue();
        assertThat(reaplicada.versao()).isEqualTo(3);
        assertThat(reaplicada.trilha()).containsExactly(
                new RegistroDeContencao(AcaoDeContencao.APLICAR, "admin-demo-01", Papel.ADMIN, "rajada suspeita", T0),
                new RegistroDeContencao(AcaoDeContencao.REVERTER, "admin-demo-01", Papel.ADMIN, "titular confirmou", T1),
                new RegistroDeContencao(AcaoDeContencao.APLICAR, "admin-demo-01", Papel.ADMIN, "nova suspeita", T2));
        assertThat(aplicada.trilha()).hasSize(1);
    }

    @Test
    void aplicarContidaOuReverterLivreEConflito() {
        assertThatThrownBy(() -> aplicada.aplicar(ADMIN, "de novo", T1))
                .isInstanceOf(ErroDeConflito.class).hasMessage("conta conta-1 já está contida");
        Contencao revertida = aplicada.reverter(ADMIN, "j", T1);
        assertThatThrownBy(() -> revertida.reverter(ADMIN, "de novo", T2))
                .isInstanceOf(ErroDeConflito.class).hasMessage("conta conta-1 não está contida");
    }

    @Test
    void soAdminAplicaOuReverte() {
        for (Usuario quem : List.of(analista("analista-demo-01"), revisor("revisor-demo-01"))) {
            String mensagem = "papel " + quem.papel() + " não aplica nem reverte contenção";
            assertThatThrownBy(() -> Contencao.aplicarEm("conta-2", quem, "j", T0))
                    .isInstanceOf(ErroDeAutorizacao.class).hasMessage(mensagem);
            assertThatThrownBy(() -> aplicada.reverter(quem, "j", T1))
                    .isInstanceOf(ErroDeAutorizacao.class).hasMessage(mensagem);
        }
    }

    @Test
    void entradasObrigatoriasEInstanteQueNaoVoltaNoTempo() {
        assertThatThrownBy(() -> Contencao.aplicarEm("conta-1", null, "j", T0))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("autor da contenção da conta conta-1 é obrigatório");
        assertThatThrownBy(() -> Contencao.aplicarEm("conta-1", ADMIN, " ", T0))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("justificativa da contenção é obrigatório");
        assertThatThrownBy(() -> Contencao.aplicarEm(" ", ADMIN, "j", T0))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("conta da contenção é obrigatório");
        assertThatThrownBy(() -> aplicada.reverter(ADMIN, "j", null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("instante da contenção é obrigatório");
        assertThatThrownBy(() -> aplicada.reverter(ADMIN, "j", T0.minusSeconds(1)))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("instante da contenção da conta conta-1 é anterior ao último registro da trilha");
        assertThat(aplicada.reverter(ADMIN, "j", T0).trilha()).hasSize(2);
    }

    @Test
    void trilhaPrecisaComecarPorAplicacao() {
        RegistroDeContencao reversao = new RegistroDeContencao(AcaoDeContencao.REVERTER, "a", Papel.ADMIN, "j", T0);

        assertThatThrownBy(() -> new Contencao("conta-1", List.of()))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("a trilha da contenção da conta conta-1 deve começar por uma aplicação");
        assertThatThrownBy(() -> new Contencao("conta-1", List.of(reversao))).isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> new Contencao("conta-1", null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("trilha da contenção da conta conta-1 é obrigatório");
    }

    @Test
    void registroValidaTodosOsCampos() {
        assertThatThrownBy(() -> new RegistroDeContencao(null, "a", Papel.ADMIN, "j", T0)).isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> new RegistroDeContencao(AcaoDeContencao.APLICAR, " ", Papel.ADMIN, "j", T0))
                .isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> new RegistroDeContencao(AcaoDeContencao.APLICAR, "a", null, "j", T0))
                .isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> new RegistroDeContencao(AcaoDeContencao.APLICAR, "a", Papel.ADMIN, "j", null))
                .isInstanceOf(ErroDeValidacao.class);
    }
}
