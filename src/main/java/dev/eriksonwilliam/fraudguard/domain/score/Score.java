package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import java.util.List;

/**
 * Score de risco explicável. O construtor garante a propriedade central: o
 * valor é exatamente a soma das contribuições, então nenhum ponto fica sem
 * motivo.
 *
 * @param contribuicoes da maior para a menor; empate em ordem de id da regra
 * @param explicacao texto legível com a faixa, o valor e os motivos principais
 */
public record Score(int valor, Faixa faixa, List<Contribuicao> contribuicoes, String explicacao) {

    public Score {
        naoNulo(faixa, "faixa do score");
        contribuicoes = List.copyOf(naoNulo(contribuicoes, "contribuições do score"));
        int soma = contribuicoes.stream().mapToInt(Contribuicao::pontos).sum();
        exigir(valor == soma, "score " + valor + " diferente da soma das contribuições, " + soma);
        exigir(valor <= ModeloDeScore.SCORE_MAXIMO, "score acima de " + ModeloDeScore.SCORE_MAXIMO + ": " + valor);
        texto(explicacao, "explicação do score");
    }
}
