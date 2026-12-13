package dev.eriksonwilliam.fraudguard.domain;

/** Entrada ou configuração que viola uma regra do domínio. Na borda HTTP, vira 400. */
public final class ErroDeValidacao extends RuntimeException {

    public ErroDeValidacao(String mensagem) {
        super(mensagem);
    }

    public ErroDeValidacao(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
