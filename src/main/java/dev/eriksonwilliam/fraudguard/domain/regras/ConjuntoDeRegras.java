package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Versão publicada das regras e seus parâmetros. Toda avaliação registra a
 * versão usada: para reproduzir uma decisão antiga basta a transação, o
 * histórico e esta versão.
 */
public record ConjuntoDeRegras(int versao, List<Regra> regras) {

    public ConjuntoDeRegras {
        exigir(versao >= 1, "versão do conjunto de regras deve ser ao menos 1");
        naoNulo(regras, "regras da versão " + versao);
        exigir(!regras.isEmpty(), "a versão " + versao + " não tem regras");
        Set<String> ids = new HashSet<>();
        for (Regra regra : regras) {
            naoNulo(regra, "regra da versão " + versao);
            exigir(ids.add(regra.id()), "id de regra repetido na versão " + versao + ": " + regra.id());
        }
        regras = List.copyOf(regras);
    }
}
