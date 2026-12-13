package dev.eriksonwilliam.fraudguard.infrastructure.eventos;

import dev.eriksonwilliam.fraudguard.application.PublicadorDeEventos;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import org.springframework.context.ApplicationEventPublisher;

/** Publica os eventos de domínio no barramento de eventos da aplicação Spring. */
public final class PublicadorDeEventosSpring implements PublicadorDeEventos {

    private final ApplicationEventPublisher eventos;

    public PublicadorDeEventosSpring(ApplicationEventPublisher eventos) {
        this.eventos = eventos;
    }

    @Override
    public void publicar(TransacaoAvaliada evento) {
        eventos.publishEvent(evento);
    }
}
