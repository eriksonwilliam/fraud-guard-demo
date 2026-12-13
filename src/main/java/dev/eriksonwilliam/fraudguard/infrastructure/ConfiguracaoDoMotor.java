package dev.eriksonwilliam.fraudguard.infrastructure;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.application.PublicadorDeEventos;
import dev.eriksonwilliam.fraudguard.application.RegistroDeAvaliacoes;
import dev.eriksonwilliam.fraudguard.infrastructure.eventos.PublicadorDeEventosSpring;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.HistoricoEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeAvaliacoesEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.CatalogoDeRegrasEmArquivo;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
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
    HistoricoDeTransacoes historicoDeTransacoes() {
        return new HistoricoEmMemoria();
    }

    @Bean
    RegistroDeAvaliacoes registroDeAvaliacoes() {
        return new RegistroDeAvaliacoesEmMemoria();
    }

    @Bean
    PublicadorDeEventos publicadorDeEventos(ApplicationEventPublisher eventos) {
        return new PublicadorDeEventosSpring(eventos);
    }

    @Bean
    AvaliarTransacao avaliarTransacao(
            CatalogoDeRegras catalogo,
            HistoricoDeTransacoes historico,
            RegistroDeAvaliacoes registro,
            PublicadorDeEventos publicador) {
        return new AvaliarTransacao(catalogo, historico, registro, publicador);
    }
}
