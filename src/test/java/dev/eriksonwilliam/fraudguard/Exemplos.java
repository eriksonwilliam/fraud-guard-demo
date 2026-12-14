package dev.eriksonwilliam.fraudguard;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import dev.eriksonwilliam.fraudguard.domain.score.FaixaDeRisco;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Transações fictícias para os testes: só o que o teste precisa variar aparece na chamada. */
public final class Exemplos {

    /** As mesmas faixas do modelo v1: 0–29, 30–59, 60–100. */
    public static final List<FaixaDeRisco> FAIXAS = List.of(
            new FaixaDeRisco(Faixa.BAIXO, 0, 29),
            new FaixaDeRisco(Faixa.MEDIO, 30, 59),
            new FaixaDeRisco(Faixa.ALTO, 60, 100));

    public static ModeloDeScore modelo(Map<String, Integer> pesos) {
        return new ModeloDeScore(1, new TreeMap<>(pesos), FAIXAS);
    }

    public static final String CONTA = "conta-teste";
    public static final Instant T0 = Instant.parse("2026-12-01T15:00:00Z");

    public static Usuario revisor(String nome) {
        return new Usuario(nome, Papel.REVISOR);
    }

    public static Usuario admin(String nome) {
        return new Usuario(nome, Papel.ADMIN);
    }

    public static Usuario analista(String nome) {
        return new Usuario(nome, Papel.ANALISTA);
    }

    private Exemplos() {
    }

    public static Transacao transacao(String id, Instant ocorridaEm) {
        return transacao(id, 10_000, "mercado", "BR", ocorridaEm);
    }

    public static Transacao transacao(String id, long valorEmCentavos, String categoria, String pais, Instant ocorridaEm) {
        return new Transacao(id, CONTA, valorEmCentavos, TipoDeTransacao.PAGAMENTO, Canal.APLICATIVO,
                categoria, pais, ocorridaEm);
    }

    public static Transacao noPais(String id, String pais, Instant ocorridaEm) {
        return transacao(id, 10_000, "mercado", pais, ocorridaEm);
    }

    public static HistoricoDaConta historico(Transacao... transacoes) {
        return new HistoricoDaConta(CONTA, List.of(transacoes));
    }

    public static HistoricoDaConta semHistorico() {
        return HistoricoDaConta.vazio(CONTA);
    }

    /**
     * Decisão cuja transação acionou exatamente as regras dadas, com o peso de
     * cada uma como contribuição: o score é a soma dos valores do mapa.
     */
    public static Decisao decisao(String transacaoId, Map<String, Integer> acionadasComPeso) {
        Map<String, Integer> pesos = new TreeMap<>(acionadasComPeso);
        pesos.putIfAbsent("R00-nao-acionada", 1);
        List<RegraAcionada> acionadas = new TreeMap<>(acionadasComPeso).keySet().stream()
                .map(id -> new RegraAcionada(id, "motivo " + id, "evidência " + id))
                .toList();
        return Decisao.tomar(new Avaliacao(transacao(transacaoId, T0), 1, acionadas), modelo(pesos));
    }

    /** Decisão de uma transação com o score pedido, vindo de uma regra só. */
    public static Decisao decisaoComScore(String transacaoId, int score) {
        return score == 0 ? decisao(transacaoId, Map.of()) : decisao(transacaoId, Map.of("R01", score));
    }
}
