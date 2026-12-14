package dev.eriksonwilliam.fraudguard.domain;

/**
 * Papel de quem age na demonstração. Cada papel acumula o anterior: o revisor
 * faz tudo que o analista faz, e o admin tudo que o revisor faz (ADR-005).
 */
public enum Papel {
    /** Avalia transações e consulta a fila. */
    ANALISTA,
    /** Também aprova, recusa e escala casos pendentes. */
    REVISOR,
    /** Também conclui casos escalados e aplica ou reverte contenção. */
    ADMIN;

    public boolean podeRevisar() {
        return this != ANALISTA;
    }
}
