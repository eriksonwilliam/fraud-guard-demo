package dev.eriksonwilliam.fraudguard.infrastructure;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeScore;
import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.application.PublicadorDeEventos;
import dev.eriksonwilliam.fraudguard.application.RegistroDeDecisoes;
import dev.eriksonwilliam.fraudguard.application.Relogio;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.infrastructure.eventos.PublicadorDeEventosSpring;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.HistoricoEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeDecisoesEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.CatalogoDeRegrasEmArquivo;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.infrastructure.score.CatalogoDeScoreEmArquivo;
import dev.eriksonwilliam.fraudguard.infrastructure.score.LeitorDeModeloDeScore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga o caso de uso aos adapters. Domínio e aplicação não conhecem o Spring. */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoDoMotor {

    @Bean
    CatalogoDeRegras catalogoDeRegras(@Value("${fraudguard.regras.versao-ativa}") int versaoAtiva) {
        return new CatalogoDeRegrasEmArquivo(new LeitorDeConjuntoDeRegras("regras"), versaoAtiva);
    }

    @Bean
    CatalogoDeScore catalogoDeScore(@Value("${fraudguard.score.versao-ativa}") int versaoAtiva, CatalogoDeRegras regras) {
        return new CatalogoDeScoreEmArquivo(new LeitorDeModeloDeScore("score"), versaoAtiva, regras);
    }

    @Bean
    HistoricoDeTransacoes historicoDeTransacoes() {
        return new HistoricoEmMemoria();
    }

    @Bean
    RegistroDeDecisoes registroDeDecisoes() {
        return new RegistroDeDecisoesEmMemoria();
    }

    @Bean
    PublicadorDeEventos publicadorDeEventos(ApplicationEventPublisher eventos) {
        return new PublicadorDeEventosSpring(eventos);
    }

    @Bean
    AvaliarTransacao avaliarTransacao(
            CatalogoDeRegras regras,
            CatalogoDeScore score,
            HistoricoDeTransacoes historico,
            RegistroDeDecisoes registro,
            PublicadorDeEventos publicador,
            Telemetria telemetria,
            Relogio relogio) {
        return new AvaliarTransacao(regras, score, historico, registro, publicador, telemetria, relogio);
    }
}
