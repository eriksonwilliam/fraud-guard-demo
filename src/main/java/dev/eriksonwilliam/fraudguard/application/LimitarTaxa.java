package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.Validacao;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Limite de taxa por cliente, como token bucket: cada cliente tem até
 * {@code capacidade} requisições de rajada, repostas à razão de
 * {@code reposicaoPorMinuto}.
 *
 * <p>Implementado no formato GCRA, equivalente ao balde de fichas: em vez de
 * contar fichas, guarda o instante teórico em que o balde volta a ficar cheio.
 * Assim só há aritmética de {@link Instant}, sem ponto flutuante, e com o
 * {@link Relogio} injetado o resultado é determinístico em teste.
 *
 * <p>Os clientes ficam num mapa em memória; um cliente cujo balde já encheu de
 * novo sai do mapa, então ele não cresce além dos clientes ativos na janela.
 */
public final class LimitarTaxa {

    private final Relogio relogio;
    private final Duration intervalo;
    private final Duration tolerancia;
    private final Map<String, Instant> cheioEm = new HashMap<>();

    public LimitarTaxa(Relogio relogio, int capacidade, int reposicaoPorMinuto) {
        Validacao.exigir(capacidade > 0, "capacidade do limite de taxa deve ser positiva");
        Validacao.exigir(reposicaoPorMinuto > 0, "reposição do limite de taxa deve ser positiva");
        this.relogio = relogio;
        this.intervalo = Duration.ofMinutes(1).dividedBy(reposicaoPorMinuto);
        this.tolerancia = intervalo.multipliedBy(capacidade - 1L);
    }

    /** Consome uma requisição do cliente, ou lança {@link LimiteExcedido} sem consumir. */
    public synchronized void registrar(String cliente) {
        Instant agora = relogio.agora();
        cheioEm.values().removeIf(instante -> !instante.isAfter(agora));
        Instant base = cheioEm.getOrDefault(cliente, agora);
        Instant liberaEm = base.minus(tolerancia);
        if (liberaEm.isAfter(agora)) {
            long milissegundos = Duration.between(agora, liberaEm).toMillis();
            throw new LimiteExcedido(Math.max(1, (milissegundos + 999) / 1000));
        }
        cheioEm.put(cliente, base.plus(intervalo));
    }
}
