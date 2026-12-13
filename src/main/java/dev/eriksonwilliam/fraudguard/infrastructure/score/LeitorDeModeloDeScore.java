package dev.eriksonwilliam.fraudguard.infrastructure.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import dev.eriksonwilliam.fraudguard.domain.score.FaixaDeRisco;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.infrastructure.json.RecursoJson;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lê uma versão do modelo de score de {@code <pasta>/modelo-v<N>.json} no
 * classpath. Como o conjunto de regras, cada versão publicada é imutável
 * (ver ADR-002).
 */
public final class LeitorDeModeloDeScore {

    private final String pasta;

    public LeitorDeModeloDeScore(String pasta) {
        this.pasta = texto(pasta, "pasta do modelo de score");
    }

    public ModeloDeScore ler(int versao) {
        String recurso = pasta + "/modelo-v" + versao + ".json";
        return converter(RecursoJson.doClasspath(recurso, Arquivo.class, "modelo de score v" + versao), versao);
    }

    static ModeloDeScore interpretar(String json, int versaoEsperada) {
        return converter(RecursoJson.deTexto(json, Arquivo.class, "modelo de score v" + versaoEsperada), versaoEsperada);
    }

    private static ModeloDeScore converter(Arquivo arquivo, int versaoEsperada) {
        naoNulo(arquivo.versao(), "versão no arquivo do modelo de score v" + versaoEsperada);
        exigir(arquivo.versao() == versaoEsperada,
                "o arquivo do modelo de score v" + versaoEsperada + " declara a versão " + arquivo.versao());
        naoNulo(arquivo.pesos(), "pesos do modelo de score v" + versaoEsperada);
        naoNulo(arquivo.faixas(), "faixas do modelo de score v" + versaoEsperada);
        List<FaixaDeRisco> faixas = arquivo.faixas().stream().map(LeitorDeModeloDeScore::paraFaixa).toList();
        return new ModeloDeScore(arquivo.versao(), new TreeMap<>(arquivo.pesos()), faixas);
    }

    private static FaixaDeRisco paraFaixa(FaixaNoArquivo faixa) {
        naoNulo(faixa, "faixa no arquivo");
        naoNulo(faixa.faixa(), "nome da faixa");
        return new FaixaDeRisco(
                faixa.faixa(),
                naoNulo(faixa.minimo(), "faixa " + faixa.faixa() + ": minimo"),
                naoNulo(faixa.maximo(), "faixa " + faixa.faixa() + ": maximo"));
    }

    record Arquivo(Integer versao, Map<String, Integer> pesos, List<FaixaNoArquivo> faixas) {
    }

    record FaixaNoArquivo(Faixa faixa, Integer minimo, Integer maximo) {
    }
}
