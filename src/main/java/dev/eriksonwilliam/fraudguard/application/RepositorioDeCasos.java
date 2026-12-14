package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.List;
import java.util.Optional;

/**
 * Porta: casos de revisão, pelo id. As duas escritas são atômicas por caso,
 * porque abertura e revisão podem chegar ao mesmo tempo: não existe gravação
 * que sobrescreva sem conferir o que está guardado.
 */
public interface RepositorioDeCasos {

    /**
     * Guarda {@code novo} se ainda não houver caso com o mesmo id e devolve o
     * caso que ficou guardado: a própria instância {@code novo}, ou a que já
     * existia, intocada. Quem chama distingue os dois pela identidade.
     */
    Caso abrirSeAusente(Caso novo);

    /**
     * Troca {@code lido} por {@code revisado} só se o caso guardado ainda
     * estiver na versão de {@code lido}. Devolve {@code false}, sem alterar
     * nada, quando outra ação gravou antes (ver {@link Caso#versao()}).
     */
    boolean substituir(Caso lido, Caso revisado);

    Optional<Caso> porId(String casoId);

    List<Caso> todos();
}
