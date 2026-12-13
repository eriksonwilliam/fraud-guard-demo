package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;

/** Porta: de onde vem a versão das regras em vigor. */
public interface CatalogoDeRegras {

    ConjuntoDeRegras ativo();
}
