package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.RegistroDeDecisoes;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import java.util.ArrayList;
import java.util.List;

/** Trilha de decisões em memória, só de acréscimo. Perde tudo ao reiniciar. */
public final class RegistroDeDecisoesEmMemoria implements RegistroDeDecisoes {

    private final List<Decisao> decisoes = new ArrayList<>();

    @Override
    public synchronized void registrar(Decisao decisao) {
        decisoes.add(decisao);
    }

    @Override
    public synchronized List<Decisao> daTransacao(String transacaoId) {
        return decisoes.stream()
                .filter(decisao -> decisao.avaliacao().transacao().id().equals(transacaoId))
                .toList();
    }
}
