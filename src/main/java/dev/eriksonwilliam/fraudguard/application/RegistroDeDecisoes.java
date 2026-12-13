package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import java.util.List;

/**
 * Porta: trilha das decisões. Só acrescenta; reavaliar uma transação gera um
 * novo registro em vez de sobrescrever o anterior.
 */
public interface RegistroDeDecisoes {

    void registrar(Decisao decisao);

    /** Decisões da transação, da mais antiga para a mais recente. */
    List<Decisao> daTransacao(String transacaoId);
}
