package dev.eriksonwilliam.fraudguard.domain;

/** O papel de quem age não permite a ação. Na borda HTTP, vira 403. */
public final class ErroDeAutorizacao extends RuntimeException {

    public ErroDeAutorizacao(String mensagem) {
        super(mensagem);
    }
}
