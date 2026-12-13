package dev.eriksonwilliam.fraudguard.domain.score;

/** Faixa de risco. Os limites numéricos de cada uma vêm do {@link ModeloDeScore} versionado. */
public enum Faixa {
    BAIXO("BAIXO"),
    MEDIO("MÉDIO"),
    ALTO("ALTO");

    private final String rotulo;

    Faixa(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Nome para leitura humana, com acento. */
    public String rotulo() {
        return rotulo;
    }
}
