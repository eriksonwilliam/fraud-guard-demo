package dev.eriksonwilliam.fraudguard.infrastructure.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.infrastructure.seguranca.PropriedadesDeSeguranca.UsuarioDaDemo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Sem senha, ou com senha curta, a aplicação não sobe; com senha, só o hash fica guardado. */
class UsuariosDaDemoTest {

    private final PasswordEncoder codificador = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Test
    void guardaOHashEOPapel() {
        String senha = "uma-senha-de-teste-longa";
        UserDetails admin = UsuariosDaDemo.montar(List.of(new UsuarioDaDemo("admin-demo-01", Papel.ADMIN, senha)), codificador)
                .loadUserByUsername("admin-demo-01");

        assertThat(admin.getPassword()).startsWith("{bcrypt}").doesNotContain(senha);
        assertThat(codificador.matches(senha, admin.getPassword())).isTrue();
        assertThat(admin.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
    }

    @Test
    void senhaAusenteOuCurtaImpedeASubida() {
        String mensagem = "senha do usuário admin-demo-01 ausente ou com menos de 12 caracteres: "
                + "defina a variável FRAUDGUARD_SENHA_ADMIN";
        for (String senha : new String[] {null, "", "curta-11-ch"}) {
            assertThatThrownBy(() -> UsuariosDaDemo.montar(
                    List.of(new UsuarioDaDemo("admin-demo-01", Papel.ADMIN, senha)), codificador))
                    .as(String.valueOf(senha)).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
        }
        assertThat(UsuariosDaDemo.montar(List.of(new UsuarioDaDemo("admin-demo-01", Papel.ADMIN, "doze-caract!")), codificador)
                .userExists("admin-demo-01")).isTrue();
    }

    @Test
    void listaVaziaNomeOuPapelAusentesImpedemASubida() {
        assertThatThrownBy(() -> UsuariosDaDemo.montar(null, codificador))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("nenhum usuário configurado em fraudguard.seguranca.usuarios");
        assertThatThrownBy(() -> UsuariosDaDemo.montar(List.of(), codificador)).isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> UsuariosDaDemo.montar(
                List.of(new UsuarioDaDemo(" ", Papel.ADMIN, "uma-senha-longa")), codificador))
                .isInstanceOf(ErroDeValidacao.class);
        assertThatThrownBy(() -> UsuariosDaDemo.montar(
                List.of(new UsuarioDaDemo("x", null, "uma-senha-longa")), codificador))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("papel do usuário x é obrigatório");
    }
}
