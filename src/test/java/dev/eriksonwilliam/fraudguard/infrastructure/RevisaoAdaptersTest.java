package dev.eriksonwilliam.fraudguard.infrastructure;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeCasosEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.tempo.RelogioDoSistema;
import java.time.Clock;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RevisaoAdaptersTest {

    @Test
    void repositorioSubstituiPorIdEPreservaAOrdemDeChegada() {
        RepositorioDeCasosEmMemoria repositorio = new RepositorioDeCasosEmMemoria();
        Caso a = Caso.abrir(decisaoComScore("a", 35), T0);
        Caso b = Caso.abrir(decisaoComScore("b", 35), T0);
        Caso aRevisado = a.aprovar("revisor-demo-01", "conferido", T0);

        repositorio.salvar(a);
        repositorio.salvar(b);
        repositorio.salvar(aRevisado);

        assertThat(repositorio.todos()).containsExactly(aRevisado, b);
        assertThat(repositorio.porId("caso-a")).contains(aRevisado);
        assertThat(repositorio.porId("caso-nenhum")).isEmpty();
    }

    @Test
    void relogioDoSistemaLeOClockInjetado() {
        assertThat(new RelogioDoSistema(Clock.fixed(T0, ZoneOffset.UTC)).agora()).isEqualTo(T0);
    }
}
