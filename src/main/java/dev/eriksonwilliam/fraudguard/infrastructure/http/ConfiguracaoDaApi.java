package dev.eriksonwilliam.fraudguard.infrastructure.http;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cabeçalho do contrato OpenAPI servido em {@code /docs}. */
@Configuration
class ConfiguracaoDaApi {

    @Bean
    OpenAPI contrato() {
        return new OpenAPI().info(new Info()
                .title("fraud-guard-demo")
                .version("0.1.0")
                .description("Antifraude demonstrativo: regras explicáveis, score com motivos e revisão humana. "
                        + "Só dados fictícios. Sem autenticação até a fase 4.")
                .license(new License().name("MIT")));
    }
}
