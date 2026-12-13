package dev.eriksonwilliam.fraudguard.domain.regras;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.Optional;

/**
 * Regra de risco com parâmetros fixos. Avaliar é função pura da transação e do
 * histórico: sem relógio, sem I/O, sem estado. O conjunto fechado de tipos
 * deixa explícito o que o motor sabe avaliar; parâmetros vêm do conjunto
 * versionado ({@link ConjuntoDeRegras}).
 */
public sealed interface Regra
        permits ValorAcimaDoLimite, Velocidade, HorarioAtipico, PaisForaDoHabitual, CategoriaDeRisco {

    String id();

    /** Regra inativa continua no conjunto versionado, mas o motor não a avalia. */
    boolean ativa();

    Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico);
}
