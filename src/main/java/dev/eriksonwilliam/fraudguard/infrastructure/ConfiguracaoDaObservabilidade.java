package dev.eriksonwilliam.fraudguard.infrastructure;

import dev.eriksonwilliam.fraudguard.application.GeradorDeId;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.infrastructure.observabilidade.FiltroDeCorrelacao;
import dev.eriksonwilliam.fraudguard.infrastructure.observabilidade.IdAleatorio;
import dev.eriksonwilliam.fraudguard.infrastructure.observabilidade.TelemetriaEmLogEMetricas;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Liga a telemetria ao log e ao Micrometer, e a correlação às requisições HTTP (ADR-006). */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoDaObservabilidade {

    @Bean
    Telemetria telemetria(MeterRegistry metricas) {
        return new TelemetriaEmLogEMetricas(metricas);
    }

    @Bean
    GeradorDeId geradorDeId() {
        return new IdAleatorio();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    FilterRegistrationBean<FiltroDeCorrelacao> filtroDeCorrelacao(GeradorDeId ids) {
        FilterRegistrationBean<FiltroDeCorrelacao> registro = new FilterRegistrationBean<>(new FiltroDeCorrelacao(ids));
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }
}
