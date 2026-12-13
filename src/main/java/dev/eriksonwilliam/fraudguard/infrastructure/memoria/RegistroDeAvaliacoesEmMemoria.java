package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.RegistroDeAvaliacoes;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import java.util.ArrayList;
import java.util.List;

/** Trilha de avaliações em memória, só de acréscimo. Perde tudo ao reiniciar. */
public final class RegistroDeAvaliacoesEmMemoria implements RegistroDeAvaliacoes {

    private final List<Avaliacao> avaliacoes = new ArrayList<>();

    @Override
    public synchronized void registrar(Avaliacao avaliacao) {
        avaliacoes.add(avaliacao);
    }

    @Override
    public synchronized List<Avaliacao> daTransacao(String transacaoId) {
        return avaliacoes.stream()
                .filter(avaliacao -> avaliacao.transacao().id().equals(transacaoId))
                .toList();
    }
}
