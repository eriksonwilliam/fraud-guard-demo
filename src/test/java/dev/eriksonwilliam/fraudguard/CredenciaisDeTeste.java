package dev.eriksonwilliam.fraudguard;

import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Senhas dos usuários da demonstração para os testes: geradas ao acaso a cada
 * execução, nunca escritas no repositório. Registrado em
 * {@code META-INF/spring.factories} só no classpath de teste, ele entrega as
 * mesmas senhas a todo contexto Spring da execução, por cima de qualquer
 * variável de ambiente.
 */
public final class CredenciaisDeTeste implements EnvironmentPostProcessor {

    private static final Map<Papel, String> SENHAS = new EnumMap<>(Papel.class);

    static {
        SecureRandom aleatorio = new SecureRandom();
        for (Papel papel : Papel.values()) {
            byte[] bytes = new byte[18];
            aleatorio.nextBytes(bytes);
            SENHAS.put(papel, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
        }
    }

    /** Usuário da demonstração com o papel, como no application.yaml. */
    public static String usuario(Papel papel) {
        return papel.name().toLowerCase() + "-demo-01";
    }

    public static String senha(Papel papel) {
        return SENHAS.get(papel);
    }

    /** Valor do cabeçalho {@code Authorization} do usuário com o papel. */
    public static String basic(Papel papel) {
        return "Basic " + Base64.getEncoder().encodeToString((usuario(papel) + ":" + senha(papel)).getBytes());
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment ambiente, SpringApplication aplicacao) {
        Map<String, Object> variaveis = new HashMap<>();
        SENHAS.forEach((papel, senha) -> variaveis.put("FRAUDGUARD_SENHA_" + papel, senha));
        ambiente.getPropertySources().addFirst(new MapPropertySource("credenciais-de-teste", variaveis));
    }
}
