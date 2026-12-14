package dev.eriksonwilliam.fraudguard.domain;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

/** Quem age: o nome vai para a trilha de auditoria, e o papel decide o que pode fazer. */
public record Usuario(String nome, Papel papel) {

    public Usuario {
        texto(nome, "usuário");
        naoNulo(papel, "papel do usuário " + nome);
    }
}
