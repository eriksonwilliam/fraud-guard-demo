package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import org.springframework.security.core.Authentication;

/**
 * Traduz a credencial autenticada para o {@link Usuario} do domínio. Cada
 * usuário da demonstração tem exatamente um papel, guardado como
 * {@code ROLE_<PAPEL>}; a hierarquia entre papéis só se aplica na autorização
 * das rotas, não aqui.
 */
final class UsuarioAutenticado {

    private static final String PREFIXO = "ROLE_";

    private UsuarioAutenticado() {
    }

    static Usuario de(Authentication autenticacao) {
        String papel = autenticacao.getAuthorities().iterator().next().getAuthority();
        return new Usuario(autenticacao.getName(), Papel.valueOf(papel.substring(PREFIXO.length())));
    }
}
