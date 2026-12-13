package dev.eriksonwilliam.fraudguard.domain.revisao;

/**
 * Estados do caso e as ações que cada um aceita:
 *
 * <pre>
 * PENDENTE ──aprovar──▶ APROVADO
 *    │     ──recusar──▶ RECUSADO
 *    └─────escalar──▶ ESCALADO ──aprovar──▶ APROVADO
 *                              ──recusar──▶ RECUSADO
 * </pre>
 *
 * APROVADO e RECUSADO são finais. Até a fase 4 não há papéis: qualquer revisor
 * conclui um caso escalado (ver ADR-003).
 */
public enum EstadoDoCaso {
    PENDENTE,
    ESCALADO,
    APROVADO,
    RECUSADO;

    public boolean naFila() {
        return this == PENDENTE || this == ESCALADO;
    }

    public boolean aceita(AcaoDeRevisao acao) {
        return switch (this) {
            case PENDENTE -> acao != AcaoDeRevisao.ABRIR;
            case ESCALADO -> acao == AcaoDeRevisao.APROVAR || acao == AcaoDeRevisao.RECUSAR;
            case APROVADO, RECUSADO -> false;
        };
    }
}
