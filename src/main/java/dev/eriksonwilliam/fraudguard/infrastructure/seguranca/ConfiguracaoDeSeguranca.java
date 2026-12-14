package dev.eriksonwilliam.fraudguard.infrastructure.seguranca;

import dev.eriksonwilliam.fraudguard.application.LimitarTaxa;
import dev.eriksonwilliam.fraudguard.application.Relogio;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Autenticação HTTP Basic e autorização por papel (ADR-005).
 *
 * <p>Os papéis formam uma hierarquia: ADMIN inclui REVISOR, que inclui
 * ANALISTA. Por isso cada rota declara só o papel mínimo.
 *
 * <p>Sem CSRF e sem sessão: a API não usa cookie, a credencial vai em cada
 * requisição, e não há formulário de navegador para forjar.
 *
 * <p>401 e 403 saem pelo mesmo tratamento de erros da API, em ProblemDetail.
 *
 * <p>Só existe com o servidor web: sem HTTP não há credencial a conferir, e os
 * testes que chamam os casos de uso direto sobem o contexto sem ele.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(PropriedadesDeSeguranca.class)
public class ConfiguracaoDeSeguranca {

    @Bean
    SecurityFilterChain cadeiaDaApi(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver erros,
            LimitarTaxa limitarTaxa) throws Exception {
        AuthenticationEntryPoint naoAutenticado = (requisicao, resposta, erro) ->
                erros.resolveException(requisicao, resposta, null, erro);
        AccessDeniedHandler semPermissao = (requisicao, resposta, erro) ->
                erros.resolveException(requisicao, resposta, null, erro);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.authenticationEntryPoint(naoAutenticado))
                .exceptionHandling(excecoes -> excecoes
                        .authenticationEntryPoint(naoAutenticado)
                        .accessDeniedHandler(semPermissao))
                .addFilterBefore(new FiltroDeLimiteDeTaxa(limitarTaxa, erros), BasicAuthenticationFilter.class)
                .authorizeHttpRequests(rotas -> rotas
                        // Métricas só para ADMIN (ADR-006). Do resto do actuator só o
                        // health está exposto (application.yaml); o que sobra responde 404.
                        .requestMatchers("/actuator/metrics", "/actuator/metrics/**").hasRole(Papel.ADMIN.name())
                        .requestMatchers("/actuator/**", "/docs", "/docs/**", "/swagger-ui/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/casos/*/aprovacao", "/casos/*/recusa", "/casos/*/escalada")
                        .hasRole(Papel.REVISOR.name())
                        .requestMatchers("/contas/**", "/contencoes").hasRole(Papel.ADMIN.name())
                        .requestMatchers(HttpMethod.POST, "/avaliacoes").hasRole(Papel.ANALISTA.name())
                        .requestMatchers(HttpMethod.GET, "/casos", "/casos/*").hasRole(Papel.ANALISTA.name())
                        .anyRequest().authenticated())
                .build();
    }

    @Bean
    static RoleHierarchy hierarquiaDePapeis() {
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role(Papel.ADMIN.name()).implies(Papel.REVISOR.name())
                .role(Papel.REVISOR.name()).implies(Papel.ANALISTA.name())
                .build();
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService usuarios(PropriedadesDeSeguranca propriedades, PasswordEncoder codificador) {
        return UsuariosDaDemo.montar(propriedades.usuarios(), codificador);
    }

    @Bean
    LimitarTaxa limitarTaxa(PropriedadesDeSeguranca propriedades, Relogio relogio) {
        return new LimitarTaxa(relogio,
                propriedades.limiteDeTaxa().capacidade(), propriedades.limiteDeTaxa().reposicaoPorMinuto());
    }
}
