package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import java.util.List;

/**
 * Porta: trilha das decisões. Só acrescenta; reavaliar uma transação gera um
 * novo registro em vez de sobrescrever o anterior.
 */
public interface RegistroDeAvaliacoes {

    void registrar(Avaliacao avaliacao);

    /** Avaliações da transação, da mais antiga para a mais recente. */
    List<Avaliacao> daTransacao(String transacaoId);
}
