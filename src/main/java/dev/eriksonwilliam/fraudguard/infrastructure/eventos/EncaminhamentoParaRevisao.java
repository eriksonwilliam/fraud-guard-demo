package dev.eriksonwilliam.fraudguard.infrastructure.eventos;

import dev.eriksonwilliam.fraudguard.application.AbrirCaso;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import org.springframework.context.event.EventListener;

/**
 * Liga os dois contextos pelo evento: a avaliação não sabe que existe revisão.
 * O listener é síncrono; quando o evento chega, a decisão já está registrada.
 */
public final class EncaminhamentoParaRevisao {

    private final AbrirCaso abrirCaso;

    public EncaminhamentoParaRevisao(AbrirCaso abrirCaso) {
        this.abrirCaso = abrirCaso;
    }

    @EventListener
    public void aoAvaliar(TransacaoAvaliada evento) {
        abrirCaso.executar(evento.transacaoId());
    }
}
