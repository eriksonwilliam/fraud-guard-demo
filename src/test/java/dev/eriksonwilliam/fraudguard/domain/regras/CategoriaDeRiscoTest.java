package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class CategoriaDeRiscoTest {

    private final CategoriaDeRisco regra = new CategoriaDeRisco("R05", true, new TreeSet<>(Set.of("apostas", "joias")));

    @Test
    void categoriaNaListaAciona() {
        assertThat(regra.avaliar(transacao("tx", 100, "apostas", "BR", T0), semHistorico()))
                .contains(new RegraAcionada("R05", "Comerciante em categoria de risco",
                        "categoria apostas está na lista de risco"));
    }

    @Test
    void categoriaForaDaListaNaoAciona() {
        assertThat(regra.avaliar(transacao("tx", 100, "mercado", "BR", T0), semHistorico())).isEmpty();
    }

    @Test
    void guardaCopiaImutavelDasCategorias() {
        TreeSet<String> categorias = new TreeSet<>(Set.of("apostas"));
        CategoriaDeRisco copia = new CategoriaDeRisco("R05", true, categorias);
        categorias.add("mercado");

        assertThat(copia.categorias()).containsExactly("apostas");
        assertThatThrownBy(() -> copia.categorias().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void categoriasObrigatoriasNaoVaziasENaoEmBranco() {
        assertThatThrownBy(() -> new CategoriaDeRisco("R05", true, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R05: categorias é obrigatório");
        assertThatThrownBy(() -> new CategoriaDeRisco("R05", true, new TreeSet<>()))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R05: categorias não pode ser vazia");
        assertThatThrownBy(() -> new CategoriaDeRisco("R05", true, new TreeSet<>(Set.of(" "))))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra R05: categoria é obrigatório");
        assertThatThrownBy(() -> new CategoriaDeRisco(null, true, new TreeSet<>(Set.of("a"))))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra é obrigatório");
    }
}
