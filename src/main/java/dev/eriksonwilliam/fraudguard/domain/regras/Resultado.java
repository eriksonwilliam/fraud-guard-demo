package dev.eriksonwilliam.fraudguard.domain.regras;

/** Desfecho da fase 1: há ou não motivo de alerta. O score entra na fase 2. */
public enum Resultado {
    SEM_ALERTA,
    COM_ALERTA
}
