package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Aciona quando a transação vem de um país em que a conta nunca transacionou.
 * Conta sem histórico não aciona: sem passado não há hábito para comparar, e
 * acusar toda primeira transação seria ruído.
 */
public record PaisForaDoHabitual(String id, boolean ativa) implements Regra {

    public PaisForaDoHabitual {
        texto(id, "id da regra");
    }

    @Override
    public Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico) {
        SortedSet<String> habituais = historico.anterioresA(transacao).stream()
                .map(Transacao::pais)
                .collect(Collectors.toCollection(TreeSet::new));
        if (habituais.isEmpty() || habituais.contains(transacao.pais())) {
            return Optional.empty();
        }
        return Optional.of(new RegraAcionada(id, "País fora do habitual da conta",
                transacao.pais() + "; habituais: " + String.join(", ", habituais)));
    }
}
