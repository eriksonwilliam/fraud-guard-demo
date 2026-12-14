package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import java.util.List;
import java.util.Optional;

/**
 * Porta: contenções, uma por conta. Como no {@link RepositorioDeCasos}, as
 * escritas são atômicas e nenhuma sobrescreve sem conferir o que está guardado.
 */
public interface RepositorioDeContencoes {

    /** Guarda a primeira contenção da conta; {@code false}, sem alterar nada, se a conta já tiver uma. */
    boolean criarSeAusente(Contencao nova);

    /** Troca {@code lida} por {@code nova} só se a guardada ainda for a versão lida. */
    boolean substituir(Contencao lida, Contencao nova);

    Optional<Contencao> daConta(String contaId);

    List<Contencao> todas();
}
