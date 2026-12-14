package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.List;
import java.util.Optional;

/** Porta: casos de revisão, pelo id. Guardar um caso com id existente substitui a versão anterior. */
public interface RepositorioDeCasos {

    void salvar(Caso caso);

    Optional<Caso> porId(String casoId);

    List<Caso> todos();
}
