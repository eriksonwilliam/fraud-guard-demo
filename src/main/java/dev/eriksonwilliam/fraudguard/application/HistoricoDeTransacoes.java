package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;

/** Porta: transações já conhecidas, por conta. */
public interface HistoricoDeTransacoes {

    HistoricoDaConta daConta(String contaId);

    /** Idempotente: registrar a mesma transação de novo não a duplica. */
    void registrar(Transacao transacao);
}
