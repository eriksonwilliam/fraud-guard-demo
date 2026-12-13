package dev.eriksonwilliam.fraudguard.domain;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import java.util.List;

/** Transações já conhecidas de uma conta, base das regras que comparam com o passado. */
public record HistoricoDaConta(String contaId, List<Transacao> transacoes) {

    public HistoricoDaConta {
        texto(contaId, "conta do histórico");
        for (Transacao transacao : naoNulo(transacoes, "transações do histórico")) {
            naoNulo(transacao, "transação do histórico da conta " + contaId);
            exigir(transacao.contaId().equals(contaId),
                    "transação " + transacao.id() + " não pertence à conta " + contaId);
        }
        transacoes = List.copyOf(transacoes);
    }

    public static HistoricoDaConta vazio(String contaId) {
        return new HistoricoDaConta(contaId, List.of());
    }

    /**
     * O que já tinha acontecido quando {@code atual} ocorreu: exclui a própria
     * transação e tudo que é posterior a ela. Por isso reavaliar uma transação
     * depois que ela entrou no histórico dá o mesmo resultado.
     */
    public List<Transacao> anterioresA(Transacao atual) {
        return transacoes.stream()
                .filter(transacao -> !transacao.id().equals(atual.id()))
                .filter(transacao -> !transacao.ocorridaEm().isAfter(atual.ocorridaEm()))
                .toList();
    }
}
