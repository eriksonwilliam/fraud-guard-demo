package dev.eriksonwilliam.fraudguard.infrastructure.sintetico;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Casos fictícios montados à mão para demonstrar cada regra do conjunto v1 e
 * as três faixas do modelo de score v1: um caso limpo, um por regra, um com
 * vários motivos, um que documenta o que a regra de país não faz (primeira
 * transação da conta) e um que cai exatamente no início da faixa média. Cada
 * caso usa uma conta própria, para que um não interfira no histórico do outro.
 */
public final class CasosDeDemonstracao {

    private CasosDeDemonstracao() {
    }

    /** Um caso: a conta já tem {@code historico} e chega {@code transacao}. */
    public record Caso(String nome, String descricao, HistoricoDaConta historico, Transacao transacao) {
    }

    private static final Instant TARDE = Instant.parse("2026-12-01T15:00:00Z");
    private static final Instant MADRUGADA = Instant.parse("2026-12-01T05:30:00Z");

    public static List<Caso> todos() {
        return List.of(
                new Caso("compra-comum",
                        "Compra no mercado, no país e no horário de sempre",
                        historico("conta-demo-01", "BR", 2),
                        transacao("demo-01", "conta-demo-01", 12_000, "mercado", "BR", TARDE)),
                new Caso("valor-alto",
                        "Compra de R$ 8.500,00, acima do limite de R$ 5.000,00",
                        historico("conta-demo-02", "BR", 2),
                        transacao("demo-02", "conta-demo-02", 850_000, "eletronicos", "BR", TARDE)),
                new Caso("rajada",
                        "Sexta transação da conta em dez minutos",
                        rajada("conta-demo-03", 5),
                        transacao("demo-03", "conta-demo-03", 4_500, "restaurante", "BR", TARDE)),
                new Caso("madrugada",
                        "Compra às 05h30 UTC (02h30 em Brasília)",
                        historico("conta-demo-04", "BR", 2),
                        transacao("demo-04", "conta-demo-04", 7_900, "farmacia", "BR", MADRUGADA)),
                new Caso("pais-novo",
                        "Conta que só transacionou no Brasil compra na Argentina",
                        historico("conta-demo-05", "BR", 3),
                        transacao("demo-05", "conta-demo-05", 23_000, "restaurante", "AR", TARDE)),
                new Caso("categoria-de-risco",
                        "Pagamento em site de apostas",
                        historico("conta-demo-06", "BR", 2),
                        transacao("demo-06", "conta-demo-06", 15_000, "apostas", "BR", TARDE)),
                new Caso("varios-motivos",
                        "Joias de R$ 9.900,00, de madrugada, num país novo para a conta",
                        historico("conta-demo-07", "BR", 3),
                        transacao("demo-07", "conta-demo-07", 990_000, "joias", "PT", MADRUGADA)),
                new Caso("primeira-transacao-no-exterior",
                        "Conta sem histórico: sem hábito, a regra de país não aciona",
                        HistoricoDaConta.vazio("conta-demo-08"),
                        transacao("demo-08", "conta-demo-08", 30_000, "restaurante", "US", TARDE)),
                new Caso("pais-novo-de-madrugada",
                        "Compra pequena num país novo, de madrugada: soma exatamente o início da faixa média",
                        historico("conta-demo-09", "BR", 2),
                        transacao("demo-09", "conta-demo-09", 6_000, "mercado", "AR", MADRUGADA)));
    }

    /** Transações antigas e espaçadas, num único país: não acionam velocidade. */
    private static HistoricoDaConta historico(String contaId, String pais, int quantidade) {
        List<Transacao> anteriores = new ArrayList<>();
        for (int i = 1; i <= quantidade; i++) {
            anteriores.add(transacao(contaId + "-anterior-" + i, contaId, 5_000 * i, "mercado", pais,
                    TARDE.minusSeconds(86_400L * i)));
        }
        return new HistoricoDaConta(contaId, anteriores);
    }

    /** Transações a cada minuto logo antes de {@link #TARDE}. */
    private static HistoricoDaConta rajada(String contaId, int quantidade) {
        List<Transacao> anteriores = new ArrayList<>();
        for (int i = 1; i <= quantidade; i++) {
            anteriores.add(transacao(contaId + "-rajada-" + i, contaId, 4_500, "restaurante", "BR",
                    TARDE.minusSeconds(60L * i)));
        }
        return new HistoricoDaConta(contaId, anteriores);
    }

    private static Transacao transacao(
            String id, String contaId, long valorEmCentavos, String categoria, String pais, Instant ocorridaEm) {
        return new Transacao(id, contaId, valorEmCentavos, TipoDeTransacao.PAGAMENTO, Canal.APLICATIVO,
                categoria, pais, ocorridaEm);
    }
}
