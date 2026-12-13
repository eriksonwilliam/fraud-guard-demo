package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Transforma regras acionadas em score. Função pura e inteira: o score é a
 * soma dos pesos das regras acionadas, sem ponto flutuante, então a mesma
 * entrada dá o mesmo score e a mesma explicação em qualquer máquina.
 */
public final class CalculadoraDeScore {

    /** Quantos motivos a explicação cita pelo nome; os demais entram somados. */
    static final int MOTIVOS_PRINCIPAIS = 3;

    private static final Comparator<Contribuicao> MAIOR_PRIMEIRO =
            Comparator.comparingInt(Contribuicao::pontos).reversed().thenComparing(Contribuicao::regraId);

    private CalculadoraDeScore() {
    }

    public static Score calcular(List<RegraAcionada> acionadas, ModeloDeScore modelo) {
        naoNulo(acionadas, "regras acionadas");
        naoNulo(modelo, "modelo de score");

        List<Contribuicao> contribuicoes = acionadas.stream()
                .map(acionada -> contribuicao(acionada, modelo))
                .sorted(MAIOR_PRIMEIRO)
                .toList();
        int valor = contribuicoes.stream().mapToInt(Contribuicao::pontos).sum();
        Faixa faixa = modelo.faixaDe(valor);
        return new Score(valor, faixa, contribuicoes, explicar(valor, faixa, contribuicoes));
    }

    private static Contribuicao contribuicao(RegraAcionada acionada, ModeloDeScore modelo) {
        Integer peso = modelo.pesos().get(acionada.regraId());
        exigir(peso != null, "regra " + acionada.regraId() + " acionada sem peso no modelo de score v" + modelo.versao());
        return new Contribuicao(acionada.regraId(), acionada.motivo(), peso);
    }

    static String explicar(int valor, Faixa faixa, List<Contribuicao> contribuicoes) {
        String cabecalho = "Risco " + faixa.rotulo() + " (" + valor + "/" + ModeloDeScore.SCORE_MAXIMO + ").";
        if (contribuicoes.isEmpty()) {
            return cabecalho + " Nenhuma regra acionada.";
        }
        String principais = contribuicoes.stream()
                .limit(MOTIVOS_PRINCIPAIS)
                .map(contribuicao -> contribuicao.motivo() + " (+" + contribuicao.pontos() + ")")
                .collect(Collectors.joining(", "));
        String explicacao = cabecalho + " Principais motivos: " + principais + ".";

        List<Contribuicao> demais = contribuicoes.stream().skip(MOTIVOS_PRINCIPAIS).toList();
        if (demais.isEmpty()) {
            return explicacao;
        }
        int pontos = demais.stream().mapToInt(Contribuicao::pontos).sum();
        String quantos = demais.size() == 1 ? "1 motivo" : demais.size() + " motivos";
        return explicacao + " Mais " + quantos + " somando +" + pontos + ".";
    }
}
