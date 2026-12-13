package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

/** Intervalo fechado {@code [minimo, maximo]} de score que corresponde a uma faixa. */
public record FaixaDeRisco(Faixa faixa, int minimo, int maximo) {

    public FaixaDeRisco {
        naoNulo(faixa, "faixa de risco");
        exigir(minimo >= 0 && maximo <= ModeloDeScore.SCORE_MAXIMO && minimo <= maximo,
                "faixa " + faixa + ": intervalo [" + minimo + ", " + maximo + "] fora de 0 a "
                        + ModeloDeScore.SCORE_MAXIMO + " ou invertido");
    }

    public boolean contem(int score) {
        return score >= minimo && score <= maximo;
    }
}
