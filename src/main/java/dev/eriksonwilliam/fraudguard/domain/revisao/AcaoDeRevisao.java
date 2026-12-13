package dev.eriksonwilliam.fraudguard.domain.revisao;

public enum AcaoDeRevisao {
    /** Registrada pelo sistema quando a decisão é encaminhada para revisão. */
    ABRIR,
    APROVAR,
    RECUSAR,
    ESCALAR
}
