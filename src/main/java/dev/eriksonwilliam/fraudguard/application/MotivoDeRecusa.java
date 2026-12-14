package dev.eriksonwilliam.fraudguard.application;

/** Por que uma requisição foi barrada antes de chegar a um caso de uso, ou por ele. */
public enum MotivoDeRecusa {
    /** 401: credencial ausente ou inválida. */
    NAO_AUTENTICADO,
    /** 403: o papel não alcança a rota ou a ação. */
    SEM_PERMISSAO,
    /** 429: limite de taxa do IP excedido. */
    LIMITE_EXCEDIDO
}
