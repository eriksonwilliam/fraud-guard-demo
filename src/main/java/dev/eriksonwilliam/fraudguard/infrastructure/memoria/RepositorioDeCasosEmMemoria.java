package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.RepositorioDeCasos;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Casos em memória, para a demonstração. Perde tudo ao reiniciar. Cada método
 * é sincronizado no repositório inteiro, o que torna atômicos o "abrir se
 * ausente" e a troca condicionada à versão.
 */
public final class RepositorioDeCasosEmMemoria implements RepositorioDeCasos {

    private final Map<String, Caso> porId = new LinkedHashMap<>();

    @Override
    public synchronized Caso abrirSeAusente(Caso novo) {
        return porId.computeIfAbsent(novo.id(), id -> novo);
    }

    @Override
    public synchronized boolean substituir(Caso lido, Caso revisado) {
        Caso guardado = porId.get(lido.id());
        if (guardado == null || guardado.versao() != lido.versao()) {
            return false;
        }
        porId.put(lido.id(), revisado);
        return true;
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
