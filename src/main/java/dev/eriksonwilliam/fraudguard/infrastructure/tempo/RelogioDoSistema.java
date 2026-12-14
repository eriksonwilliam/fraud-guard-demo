package dev.eriksonwilliam.fraudguard.infrastructure.tempo;

import dev.eriksonwilliam.fraudguard.application.Relogio;
import java.time.Clock;
import java.time.Instant;

/** Relógio real, em UTC. O {@link Clock} entra pelo construtor para o adapter ser testável. */
public final class RelogioDoSistema implements Relogio {

    private final Clock clock;

    public RelogioDoSistema(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Instant agora() {
        return clock.instant();
    }
}
