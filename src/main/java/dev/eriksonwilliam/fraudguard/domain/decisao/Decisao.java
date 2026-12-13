package dev.eriksonwilliam.fraudguard.domain.decisao;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.score.CalculadoraDeScore;
import dev.eriksonwilliam.fraudguard.domain.score.Contribuicao;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.domain.score.Score;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decisão completa sobre uma transação: a avaliação das regras (fase 1) e o
 * score calculado sobre ela (fase 2), com as versões de regras e de modelo
 * usadas. Com a transação, o histórico e as duas versões, a decisão se
 * reproduz por inteiro.
 *
 * <p>Fica num pacote próprio porque depende de {@code regras} e de
 * {@code score}; assim nenhum dos dois depende do outro em ciclo.
 */
public record Decisao(Avaliacao avaliacao, int versaoDoModeloDeScore, Score score) {

    public Decisao {
        naoNulo(avaliacao, "avaliação da decisão");
        exigir(versaoDoModeloDeScore >= 1, "versão do modelo de score da decisão deve ser ao menos 1");
        naoNulo(score, "score da decisão");
        Set<String> acionadas = avaliacao.acionadas().stream().map(RegraAcionada::regraId).collect(Collectors.toSet());
        Set<String> pontuadas = score.contribuicoes().stream().map(Contribuicao::regraId).collect(Collectors.toSet());
        exigir(acionadas.equals(pontuadas),
                "o score da transação " + avaliacao.transacao().id() + " não corresponde às regras acionadas");
    }

    public static Decisao tomar(Avaliacao avaliacao, ModeloDeScore modelo) {
        naoNulo(avaliacao, "avaliação");
        naoNulo(modelo, "modelo de score");
        return new Decisao(avaliacao, modelo.versao(), CalculadoraDeScore.calcular(avaliacao.acionadas(), modelo));
    }
}
