package dev.eriksonwilliam.fraudguard.infrastructure;

import dev.eriksonwilliam.fraudguard.application.AbrirCaso;
import dev.eriksonwilliam.fraudguard.application.ConsultarCasos;
import dev.eriksonwilliam.fraudguard.application.RegistroDeDecisoes;
import dev.eriksonwilliam.fraudguard.application.Relogio;
import dev.eriksonwilliam.fraudguard.application.RepositorioDeCasos;
import dev.eriksonwilliam.fraudguard.application.RevisarCaso;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.infrastructure.eventos.EncaminhamentoParaRevisao;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeCasosEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.tempo.RelogioDoSistema;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga a revisão humana aos adapters e ao evento de avaliação. */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoDaRevisao {

    @Bean
    Relogio relogio() {
        return new RelogioDoSistema(Clock.systemUTC());
    }

    @Bean
    RepositorioDeCasos repositorioDeCasos() {
        return new RepositorioDeCasosEmMemoria();
    }

    @Bean
    AbrirCaso abrirCaso(
            RegistroDeDecisoes decisoes, RepositorioDeCasos casos, Relogio relogio, Telemetria telemetria) {
        return new AbrirCaso(decisoes, casos, relogio, telemetria);
    }

    @Bean
    ConsultarCasos consultarCasos(RepositorioDeCasos casos) {
        return new ConsultarCasos(casos);
    }

    @Bean
    RevisarCaso revisarCaso(
            ConsultarCasos consulta, RepositorioDeCasos casos, Relogio relogio, Telemetria telemetria) {
        return new RevisarCaso(consulta, casos, relogio, telemetria);
    }

    @Bean
    EncaminhamentoParaRevisao encaminhamentoParaRevisao(AbrirCaso abrirCaso) {
        return new EncaminhamentoParaRevisao(abrirCaso);
    }
}
