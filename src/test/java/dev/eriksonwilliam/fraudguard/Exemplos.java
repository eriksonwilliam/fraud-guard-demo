package dev.eriksonwilliam.fraudguard;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Instant;
import java.util.List;

/** Transações fictícias para os testes: só o que o teste precisa variar aparece na chamada. */
public final class Exemplos {

    public static final String CONTA = "conta-teste";
    public static final Instant T0 = Instant.parse("2026-12-01T15:00:00Z");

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
}
