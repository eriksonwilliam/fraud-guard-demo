package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.time.Duration;

/**
 * Porta: o que aconteceu, para quem opera a demonstração acompanhar as
 * decisões por log e métricas (ADR-006). Os casos de uso só avisam depois que
 * o fato está gravado; uma ação que falhou não vira evento.
 *
 * <p>O adapter decide o que publicar, mas o contrato é não expor valor,
 * justificativa nem credencial: só ids fictícios, versões e enums.
 */
public interface Telemetria {

    void transacaoAvaliada(Decisao decisao, Duration duracao);

    void casoAberto(Caso caso);

    /** O caso já com a nova entrada no fim da trilha. */
    void casoRevisado(Caso caso);

    /** A contenção já com a nova entrada no fim da trilha. */
    void contencaoAlterada(Contencao contencao);

    void requisicaoRecusada(MotivoDeRecusa motivo);
}
