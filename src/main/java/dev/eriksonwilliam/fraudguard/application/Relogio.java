package dev.eriksonwilliam.fraudguard.application;

import java.time.Instant;

/** Porta: o instante atual, em UTC. Injetado para que os testes controlem o tempo. */
public interface Relogio {

    Instant agora();
}
