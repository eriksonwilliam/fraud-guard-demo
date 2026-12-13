package dev.eriksonwilliam.fraudguard.domain.regras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConjuntoDeRegrasTest {

    private final Regra regra = new PaisForaDoHabitual("R04", true);

    @Test
    void guardaCopiaImutavel() {
        List<Regra> regras = new ArrayList<>(List.of(regra));
        ConjuntoDeRegras conjunto = new ConjuntoDeRegras(1, regras);
        regras.clear();

        assertThat(conjunto.regras()).containsExactly(regra);
        assertThatThrownBy(() -> conjunto.regras().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void versaoComecaEmUm() {
        assertThatThrownBy(() -> new ConjuntoDeRegras(0, List.of(regra)))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("versão do conjunto de regras deve ser ao menos 1");
    }

    @Test
    void regrasObrigatoriasENaoVazias() {
        assertThatThrownBy(() -> new ConjuntoDeRegras(1, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regras da versão 1 é obrigatório");
        assertThatThrownBy(() -> new ConjuntoDeRegras(1, List.of()))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("a versão 1 não tem regras");
        assertThatThrownBy(() -> new ConjuntoDeRegras(1, Arrays.asList(regra, null)))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("regra da versão 1 é obrigatório");
    }

    @Test
    void idRepetidoERecusado() {
        assertThatThrownBy(() -> new ConjuntoDeRegras(2, List.of(regra, new PaisForaDoHabitual("R04", false))))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id de regra repetido na versão 2: R04");
    }
}
