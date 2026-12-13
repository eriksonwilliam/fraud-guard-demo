package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.Regra;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Versão publicada do score: o peso inteiro de cada regra e as faixas de risco.
 *
 * <p>Os pesos somam no máximo {@value #SCORE_MAXIMO}, então o score, que é a
 * soma dos pesos das regras acionadas, nunca passa do máximo e não precisa de
 * teto: a soma das contribuições é exatamente o score. As faixas cobrem de 0 a
 * {@value #SCORE_MAXIMO} sem buraco nem sobreposição, em ordem.
 */
public record ModeloDeScore(int versao, SortedMap<String, Integer> pesos, List<FaixaDeRisco> faixas) {

    public static final int SCORE_MAXIMO = 100;

    public ModeloDeScore {
        exigir(versao >= 1, "versão do modelo de score deve ser ao menos 1");
        pesos = validarPesos(versao, pesos);
        faixas = validarFaixas(versao, faixas);
    }

    public Faixa faixaDe(int score) {
        return faixas.stream()
                .filter(faixa -> faixa.contem(score))
                .findFirst()
                .orElseThrow(() -> new ErroDeValidacao("score fora de 0 a " + SCORE_MAXIMO + ": " + score))
                .faixa();
    }

    /**
     * Confere o modelo contra o conjunto de regras com que vai trabalhar: toda
     * regra ativa precisa de peso, e todo peso precisa ser de uma regra que existe.
     */
    public void validarContra(ConjuntoDeRegras conjunto) {
        Set<String> ids = conjunto.regras().stream().map(Regra::id).collect(Collectors.toSet());
        for (Regra regra : conjunto.regras()) {
            exigir(!regra.ativa() || pesos.containsKey(regra.id()),
                    "regra ativa " + regra.id() + " da versão " + conjunto.versao() + " sem peso no modelo de score v"
                            + versao);
        }
        for (String regraId : pesos.keySet()) {
            exigir(ids.contains(regraId), "o modelo de score v" + versao + " tem peso para a regra " + regraId
                    + ", que não existe na versão " + conjunto.versao() + " das regras");
        }
    }

    private static SortedMap<String, Integer> validarPesos(int versao, Map<String, Integer> pesos) {
        naoNulo(pesos, "pesos do modelo de score v" + versao);
        exigir(!pesos.isEmpty(), "o modelo de score v" + versao + " não tem pesos");
        int soma = 0;
        for (Map.Entry<String, Integer> peso : pesos.entrySet()) {
            texto(peso.getKey(), "id de regra no modelo de score v" + versao);
            naoNulo(peso.getValue(), "peso da regra " + peso.getKey());
            exigir(peso.getValue() >= 1, "peso da regra " + peso.getKey() + " deve ser ao menos 1");
            soma += peso.getValue();
        }
        exigir(soma <= SCORE_MAXIMO,
                "os pesos do modelo de score v" + versao + " somam " + soma + ", acima de " + SCORE_MAXIMO);
        return Collections.unmodifiableSortedMap(new TreeMap<>(pesos));
    }

    private static List<FaixaDeRisco> validarFaixas(int versao, List<FaixaDeRisco> faixas) {
        naoNulo(faixas, "faixas do modelo de score v" + versao);
        exigir(!faixas.isEmpty(), "o modelo de score v" + versao + " não tem faixas");
        Set<Faixa> vistas = EnumSet.noneOf(Faixa.class);
        int esperado = 0;
        for (FaixaDeRisco faixa : faixas) {
            naoNulo(faixa, "faixa do modelo de score v" + versao);
            exigir(vistas.add(faixa.faixa()), "faixa " + faixa.faixa() + " repetida no modelo de score v" + versao);
            exigir(faixa.minimo() == esperado, "a faixa " + faixa.faixa() + " do modelo de score v" + versao
                    + " deveria começar em " + esperado + ", começa em " + faixa.minimo());
            esperado = faixa.maximo() + 1;
        }
        exigir(esperado == SCORE_MAXIMO + 1,
                "as faixas do modelo de score v" + versao + " terminam em " + (esperado - 1) + ", não em " + SCORE_MAXIMO);
        return List.copyOf(faixas);
    }
}
