package dev.eriksonwilliam.fraudguard.infrastructure.sintetico;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Gera transações fictícias em volume. {@link Random} tem o algoritmo fixado
 * pela especificação do Java: a mesma semente produz a mesma massa em qualquer
 * JVM. Os identificadores são sequenciais ({@code conta-0001}, {@code tx-000001})
 * e não imitam documento, cartão ou pessoa.
 */
public final class GeradorDeMassaSintetica {

    static final List<String> CATEGORIAS = List.of(
            "mercado", "combustivel", "farmacia", "restaurante", "eletronicos", "apostas", "joias");
    static final List<String> PAISES_NO_EXTERIOR = List.of("AR", "PT", "US");
    static final int VALOR_MINIMO_EM_CENTAVOS = 1_000;
    static final int AMPLITUDE_DO_VALOR_EM_CENTAVOS = 600_000;
    static final int MAIOR_INTERVALO_EM_SEGUNDOS = 1_800;

    private final long semente;

    public GeradorDeMassaSintetica(long semente) {
        this.semente = semente;
    }

    /** Transações em ordem cronológica a partir de {@code inicio}. */
    public List<Transacao> gerar(int quantidade, int contas, Instant inicio) {
        exigir(quantidade >= 1, "quantidade deve ser ao menos 1");
        exigir(contas >= 1, "contas deve ser ao menos 1");
        naoNulo(inicio, "início da massa");

        Random aleatorio = new Random(semente);
        List<Transacao> transacoes = new ArrayList<>(quantidade);
        Instant instante = inicio;
        for (int i = 1; i <= quantidade; i++) {
            instante = instante.plusSeconds(1 + aleatorio.nextInt(MAIOR_INTERVALO_EM_SEGUNDOS));
            transacoes.add(new Transacao(
                    "tx-%06d".formatted(i),
                    "conta-%04d".formatted(1 + aleatorio.nextInt(contas)),
                    VALOR_MINIMO_EM_CENTAVOS + aleatorio.nextInt(AMPLITUDE_DO_VALOR_EM_CENTAVOS),
                    sortear(aleatorio, TipoDeTransacao.values()),
                    sortear(aleatorio, Canal.values()),
                    CATEGORIAS.get(aleatorio.nextInt(CATEGORIAS.size())),
                    // Nove em cada dez no Brasil; o resto no exterior.
                    aleatorio.nextInt(10) == 0
                            ? PAISES_NO_EXTERIOR.get(aleatorio.nextInt(PAISES_NO_EXTERIOR.size()))
                            : "BR",
                    instante));
        }
        return List.copyOf(transacoes);
    }

    private static <T> T sortear(Random aleatorio, T[] opcoes) {
        return opcoes[aleatorio.nextInt(opcoes.length)];
    }
}
