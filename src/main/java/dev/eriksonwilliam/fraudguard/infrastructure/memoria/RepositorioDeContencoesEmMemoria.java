package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import dev.eriksonwilliam.fraudguard.application.RepositorioDeContencoes;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contenções em memória, para a demonstração. Perde tudo ao reiniciar. Cada
 * método é sincronizado no repositório inteiro, o que torna atômicas a criação
 * e a troca condicionada à versão.
 */
public final class RepositorioDeContencoesEmMemoria implements RepositorioDeContencoes {

    private final Map<String, Contencao> porConta = new LinkedHashMap<>();

    @Override
    public synchronized boolean criarSeAusente(Contencao nova) {
        return porConta.putIfAbsent(nova.contaId(), nova) == null;
    }

    @Override
    public synchronized boolean substituir(Contencao lida, Contencao nova) {
        Contencao guardada = porConta.get(lida.contaId());
        if (guardada == null || guardada.versao() != lida.versao()) {
            return false;
        }
        porConta.put(lida.contaId(), nova);
        return true;
    }

    @Override
    public synchronized Optional<Contencao> daConta(String contaId) {
        return Optional.ofNullable(porConta.get(contaId));
    }

    @Override
    public synchronized List<Contencao> todas() {
        return List.copyOf(porConta.values());
    }
}
