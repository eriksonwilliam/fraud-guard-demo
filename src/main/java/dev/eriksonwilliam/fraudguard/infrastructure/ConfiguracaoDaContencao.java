package dev.eriksonwilliam.fraudguard.infrastructure;

import dev.eriksonwilliam.fraudguard.application.ConsultarContencoes;
import dev.eriksonwilliam.fraudguard.application.ConterConta;
import dev.eriksonwilliam.fraudguard.application.Relogio;
import dev.eriksonwilliam.fraudguard.application.RepositorioDeContencoes;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeContencoesEmMemoria;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga a contenção simulada aos adapters. */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoDaContencao {

    @Bean
    RepositorioDeContencoes repositorioDeContencoes() {
        return new RepositorioDeContencoesEmMemoria();
    }

    @Bean
    ConterConta conterConta(RepositorioDeContencoes contencoes, Relogio relogio, Telemetria telemetria) {
        return new ConterConta(contencoes, relogio, telemetria);
    }

    @Bean
    ConsultarContencoes consultarContencoes(RepositorioDeContencoes contencoes) {
        return new ConsultarContencoes(contencoes);
    }
}
