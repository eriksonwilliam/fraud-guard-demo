package dev.eriksonwilliam.fraudguard.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UsuarioTest {

    @Test
    void soAnalistaNaoRevisa() {
        assertThat(Papel.ANALISTA.podeRevisar()).isFalse();
        assertThat(Papel.REVISOR.podeRevisar()).isTrue();
        assertThat(Papel.ADMIN.podeRevisar()).isTrue();
    }

    @Test
    void papelEmOrdemCrescenteDePermissao() {
        assertThat(Papel.values()).containsExactly(Papel.ANALISTA, Papel.REVISOR, Papel.ADMIN);
    }

    @Test
    void nomeEPapelSaoObrigatorios() {
        assertThatThrownBy(() -> new Usuario(" ", Papel.ADMIN))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("usuário é obrigatório");
        assertThatThrownBy(() -> new Usuario("admin-demo-01", null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("papel do usuário admin-demo-01 é obrigatório");
    }
}
