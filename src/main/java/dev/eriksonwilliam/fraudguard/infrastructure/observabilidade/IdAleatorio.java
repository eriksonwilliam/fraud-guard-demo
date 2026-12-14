package dev.eriksonwilliam.fraudguard.infrastructure.observabilidade;

import dev.eriksonwilliam.fraudguard.application.GeradorDeId;
import java.util.UUID;

/** UUID aleatório: sem coordenação entre instâncias e sem revelar ordem nem horário. */
public final class IdAleatorio implements GeradorDeId {

    @Override
    public String novo() {
        return UUID.randomUUID().toString();
    }
}
