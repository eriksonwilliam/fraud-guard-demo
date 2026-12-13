package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;

/** Porta: de onde vem a versão do modelo de score em vigor. */
public interface CatalogoDeScore {

    ModeloDeScore ativo();
}
