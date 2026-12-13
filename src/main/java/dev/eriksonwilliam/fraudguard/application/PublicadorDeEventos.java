package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;

/** Porta: avisa o resto do sistema de que uma transação foi avaliada. */
public interface PublicadorDeEventos {

    void publicar(TransacaoAvaliada evento);
}
