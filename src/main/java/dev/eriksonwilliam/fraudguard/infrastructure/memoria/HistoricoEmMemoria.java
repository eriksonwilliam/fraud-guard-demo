package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Histórico em memória, para a demonstração. Perde tudo ao reiniciar. */
public final class HistoricoEmMemoria implements HistoricoDeTransacoes {

    private final Map<String, Map<String, Transacao>> porConta = new HashMap<>();

    @Override
    public synchronized HistoricoDaConta daConta(String contaId) {
        Map<String, Transacao> transacoes = porConta.getOrDefault(contaId, Map.of());
        return new HistoricoDaConta(contaId, List.copyOf(transacoes.values()));
    }

    @Override
    public synchronized void registrar(Transacao transacao) {
        porConta.computeIfAbsent(transacao.contaId(), conta -> new LinkedHashMap<>())
                .put(transacao.id(), transacao);
    }
}
