package dev.eriksonwilliam.fraudguard.domain.revisao;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Ordem de trabalho dos revisores: escalados primeiro, depois maior score,
 * depois o mais antigo, com o id desempatando. A ordem é total, então não
 * depende da ordem em que os casos foram guardados.
 */
public final class Fila {

    static final Comparator<Caso> PRIORIDADE = Comparator
            .comparing((Caso caso) -> caso.estado() != EstadoDoCaso.ESCALADO)
            .thenComparing(Comparator.comparingInt((Caso caso) -> caso.decisao().score().valor()).reversed())
            .thenComparing(Caso::abertoEm)
            .thenComparing(Caso::id);

    private Fila() {
    }

    /** Só os casos que ainda esperam revisão, em ordem de prioridade. */
    public static List<Caso> ordenar(Collection<Caso> casos) {
        return casos.stream().filter(caso -> caso.estado().naFila()).sorted(PRIORIDADE).toList();
    }
}
