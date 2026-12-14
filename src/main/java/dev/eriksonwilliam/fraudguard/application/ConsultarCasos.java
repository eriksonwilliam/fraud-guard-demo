package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.Fila;
import java.util.List;

/** Casos de uso de leitura: a fila de trabalho e o detalhe de um caso, inclusive concluído. */
public final class ConsultarCasos {

    private final RepositorioDeCasos casos;

    public ConsultarCasos(RepositorioDeCasos casos) {
        this.casos = casos;
    }

    /** Casos pendentes e escalados, em ordem de prioridade (ver {@link Fila}). */
    public List<Caso> fila() {
        return Fila.ordenar(casos.todos());
    }

    /** Score, explicação, regras acionadas e trilha completa do caso. */
    public Caso detalhe(String casoId) {
        Validacao.texto(casoId, "caso");
        return casos.porId(casoId).orElseThrow(() -> new NaoEncontrado("caso " + casoId + " não encontrado"));
    }
}
