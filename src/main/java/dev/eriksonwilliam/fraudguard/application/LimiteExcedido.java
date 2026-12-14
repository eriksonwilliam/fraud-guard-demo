package dev.eriksonwilliam.fraudguard.application;

/** O cliente passou do limite de requisições. Na borda HTTP, vira 429 com {@code Retry-After}. */
public final class LimiteExcedido extends RuntimeException {

    private final long segundosParaTentarDeNovo;

    public LimiteExcedido(long segundosParaTentarDeNovo) {
        super("limite de requisições excedido; tente de novo em " + segundosParaTentarDeNovo + " s");
        this.segundosParaTentarDeNovo = segundosParaTentarDeNovo;
    }

    public long segundosParaTentarDeNovo() {
        return segundosParaTentarDeNovo;
    }
}
