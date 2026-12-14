package dev.eriksonwilliam.fraudguard.infrastructure.seguranca;

import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.infrastructure.seguranca.PropriedadesDeSeguranca.UsuarioDaDemo;
import java.util.List;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Monta os usuários em memória. Senha ausente ou curta impede a aplicação de
 * subir: é melhor falhar na largada do que subir com credencial fraca. A senha
 * em texto só existe durante a subida; o que fica guardado é o hash.
 */
final class UsuariosDaDemo {

    static final int TAMANHO_MINIMO_DA_SENHA = 12;

    private UsuariosDaDemo() {
    }

    static InMemoryUserDetailsManager montar(List<UsuarioDaDemo> usuarios, PasswordEncoder codificador) {
        Validacao.exigir(usuarios != null && !usuarios.isEmpty(), "nenhum usuário configurado em fraudguard.seguranca.usuarios");
        List<UserDetails> detalhes = usuarios.stream().map(usuario -> montar(usuario, codificador)).toList();
        return new InMemoryUserDetailsManager(detalhes);
    }

    private static UserDetails montar(UsuarioDaDemo usuario, PasswordEncoder codificador) {
        Validacao.texto(usuario.nome(), "nome de usuário em fraudguard.seguranca.usuarios");
        Validacao.naoNulo(usuario.papel(), "papel do usuário " + usuario.nome());
        Validacao.exigir(usuario.senha() != null && usuario.senha().length() >= TAMANHO_MINIMO_DA_SENHA,
                "senha do usuário " + usuario.nome() + " ausente ou com menos de " + TAMANHO_MINIMO_DA_SENHA
                        + " caracteres: defina a variável FRAUDGUARD_SENHA_" + usuario.papel());
        return User.withUsername(usuario.nome())
                .password(codificador.encode(usuario.senha()))
                .roles(usuario.papel().name())
                .build();
    }
}
