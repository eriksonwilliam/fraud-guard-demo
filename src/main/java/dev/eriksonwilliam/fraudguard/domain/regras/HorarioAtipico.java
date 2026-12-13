package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Aciona quando a hora UTC da transação está em {@code [horaInicio, horaFim)}.
 * Com {@code horaInicio > horaFim} a faixa atravessa a meia-noite (ex.: 22 a 3).
 * A faixa é sempre em UTC: o motor não conhece o fuso do cliente.
 */
public record HorarioAtipico(String id, boolean ativa, int horaInicio, int horaFim) implements Regra {

    public HorarioAtipico {
        texto(id, "id da regra");
        exigir(horaInicio >= 0 && horaInicio <= 23, "regra " + id + ": horaInicio deve estar entre 0 e 23");
        exigir(horaFim >= 0 && horaFim <= 23, "regra " + id + ": horaFim deve estar entre 0 e 23");
        exigir(horaInicio != horaFim, "regra " + id + ": horaInicio e horaFim não podem ser iguais");
    }

    @Override
    public Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico) {
        int hora = transacao.ocorridaEm().atZone(ZoneOffset.UTC).getHour();
        boolean naFaixa = horaInicio < horaFim
                ? hora >= horaInicio && hora < horaFim
                : hora >= horaInicio || hora < horaFim;
        if (!naFaixa) {
            return Optional.empty();
        }
        return Optional.of(new RegraAcionada(id, "Horário atípico",
                "%02dh UTC, dentro da faixa %02dh–%02dh UTC".formatted(hora, horaInicio, horaFim)));
    }
}
