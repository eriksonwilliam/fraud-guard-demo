package dev.eriksonwilliam.fraudguard.application;

/** Porta: identificadores novos e únicos. Injetado para que os testes saibam o id que vai sair. */
public interface GeradorDeId {

    String novo();
}
