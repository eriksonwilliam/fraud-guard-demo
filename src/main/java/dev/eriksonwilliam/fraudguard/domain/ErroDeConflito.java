package dev.eriksonwilliam.fraudguard.domain;

/** Ação incompatível com o estado atual (ex.: revisar caso já concluído). Na borda HTTP, vira 409. */
public final class ErroDeConflito extends RuntimeException {

    public ErroDeConflito(String mensagem) {
        super(mensagem);
    }
}
