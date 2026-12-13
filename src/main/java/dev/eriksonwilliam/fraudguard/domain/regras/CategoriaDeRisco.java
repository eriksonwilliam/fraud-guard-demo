package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.Collections;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

/** Aciona quando a categoria do comerciante está na lista de risco do conjunto. */
public record CategoriaDeRisco(String id, boolean ativa, SortedSet<String> categorias) implements Regra {

    public CategoriaDeRisco {
        texto(id, "id da regra");
        naoNulo(categorias, "regra " + id + ": categorias");
        exigir(!categorias.isEmpty(), "regra " + id + ": categorias não pode ser vazia");
        for (String categoria : categorias) {
            texto(categoria, "regra " + id + ": categoria");
        }
        categorias = Collections.unmodifiableSortedSet(new TreeSet<>(categorias));
    }

    @Override
    public Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico) {
        if (!categorias.contains(transacao.categoriaDoComerciante())) {
            return Optional.empty();
        }
        return Optional.of(new RegraAcionada(id, "Comerciante em categoria de risco",
                "categoria " + transacao.categoriaDoComerciante() + " está na lista de risco"));
    }
}
