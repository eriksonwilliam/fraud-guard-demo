package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.Comparator;
import java.util.Optional;

/**
 * Avalia uma transação contra um conjunto de regras. Função pura: a mesma
 * transação, o mesmo histórico e a mesma versão produzem sempre a mesma
 * avaliação, e a ordem das regras no conjunto não altera a saída.
 */
public final class MotorDeRegras {

    private MotorDeRegras() {
    }

    public static Avaliacao avaliar(Transacao transacao, HistoricoDaConta historico, ConjuntoDeRegras conjunto) {
        naoNulo(transacao, "transação");
        naoNulo(historico, "histórico");
        naoNulo(conjunto, "conjunto de regras");
        exigir(historico.contaId().equals(transacao.contaId()),
                "histórico da conta " + historico.contaId() + " não serve para a transação " + transacao.id()
                        + " da conta " + transacao.contaId());

        var acionadas = conjunto.regras().stream()
                .filter(Regra::ativa)
                .map(regra -> regra.avaliar(transacao, historico))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(RegraAcionada::regraId))
                .toList();
        return new Avaliacao(transacao, conjunto.versao(), acionadas);
    }
}
