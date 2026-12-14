package dev.eriksonwilliam.fraudguard.infrastructure.http;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cabeçalho do contrato OpenAPI servido em {@code /docs}, com HTTP Basic em todas as rotas. */
@Configuration
class ConfiguracaoDaApi {

    private static final String BASIC = "basic";

    @Bean
    OpenAPI contrato() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(BASIC,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC))
                .info(new Info()
                .title("fraud-guard-demo")
                .version("1.0.0")
                .description("Antifraude demonstrativo: regras explicáveis, score com motivos e revisão humana. "
                        + "Só dados fictícios. HTTP Basic com papéis ANALISTA, REVISOR e ADMIN; cada papel inclui o anterior.")
                .license(new License().name("MIT")));
    }
}
