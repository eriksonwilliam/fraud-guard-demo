package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Aciona quando a conta passa de {@code maximoNaJanela} transações na janela que
 * termina na transação avaliada, contando ela própria. A janela é fechada nas
 * duas pontas: uma transação ocorrida exatamente {@code janela} antes conta.
 */
public record Velocidade(String id, boolean ativa, int maximoNaJanela, Duration janela) implements Regra {

    public Velocidade {
        texto(id, "id da regra");
        exigir(maximoNaJanela >= 1, "regra " + id + ": maximoNaJanela deve ser ao menos 1");
        naoNulo(janela, "regra " + id + ": janela");
        exigir(janela.isPositive(), "regra " + id + ": janela deve ser positiva");
    }

    @Override
    public Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico) {
        Instant inicio = transacao.ocorridaEm().minus(janela);
        long naJanela = 1 + historico.anterioresA(transacao).stream()
                .filter(anterior -> !anterior.ocorridaEm().isBefore(inicio))
                .count();
        if (naJanela <= maximoNaJanela) {
            return Optional.empty();
        }
        return Optional.of(new RegraAcionada(id, "Muitas transações em pouco tempo",
                naJanela + " transações em " + janela + " (máximo " + maximoNaJanela + ")"));
    }
}
