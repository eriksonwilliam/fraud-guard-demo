package dev.eriksonwilliam.fraudguard.domain;

/** O que foi pedido não existe. Na borda HTTP, vira 404. */
public final class NaoEncontrado extends RuntimeException {

    public NaoEncontrado(String mensagem) {
        super(mensagem);
    }
}
