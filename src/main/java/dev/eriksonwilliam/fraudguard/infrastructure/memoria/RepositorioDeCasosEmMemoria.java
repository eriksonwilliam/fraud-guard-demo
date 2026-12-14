package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.RepositorioDeCasos;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Casos em memória, para a demonstração. Perde tudo ao reiniciar. */
public final class RepositorioDeCasosEmMemoria implements RepositorioDeCasos {

    private final Map<String, Caso> porId = new LinkedHashMap<>();

    @Override
    public synchronized void salvar(Caso caso) {
        porId.put(caso.id(), caso);
    }

    @Override
    public synchronized Optional<Caso> porId(String casoId) {
        return Optional.ofNullable(porId.get(casoId));
    }

    @Override
    public synchronized List<Caso> todos() {
        return List.copyOf(porId.values());
    }
}
