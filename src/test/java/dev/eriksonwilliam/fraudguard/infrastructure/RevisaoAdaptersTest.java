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
    void abrirSeAusenteGuardaOPrimeiroEDevolveOExistenteIntocado() {
        RepositorioDeCasosEmMemoria repositorio = new RepositorioDeCasosEmMemoria();
        Caso primeiro = Caso.abrir(decisaoComScore("a", 35), T0);
        Caso concorrente = Caso.abrir(decisaoComScore("a", 35), T0.plusSeconds(1));

        assertThat(repositorio.abrirSeAusente(primeiro)).isSameAs(primeiro);
        assertThat(repositorio.abrirSeAusente(concorrente)).isSameAs(primeiro);
        assertThat(repositorio.todos()).containsExactly(primeiro);
    }

    @Test
    void substituirSoTrocaAVersaoLidaEPreservaAOrdemDeChegada() {
        RepositorioDeCasosEmMemoria repositorio = new RepositorioDeCasosEmMemoria();
        Caso a = repositorio.abrirSeAusente(Caso.abrir(decisaoComScore("a", 35), T0));
        Caso b = repositorio.abrirSeAusente(Caso.abrir(decisaoComScore("b", 35), T0));
        Caso aAprovado = a.aprovar("revisor-demo-01", "conferido", T0);
        Caso aRecusado = a.recusar("revisor-demo-02", "fraude", T0);

        assertThat(repositorio.substituir(a, aAprovado)).isTrue();
        assertThat(repositorio.substituir(a, aRecusado)).isFalse();

        assertThat(repositorio.todos()).containsExactly(aAprovado, b);
        assertThat(repositorio.porId("caso-a")).contains(aAprovado);
        assertThat(repositorio.porId("caso-nenhum")).isEmpty();
    }

    @Test
    void substituirCasoNuncaGuardadoNaoGuardaNada() {
        RepositorioDeCasosEmMemoria repositorio = new RepositorioDeCasosEmMemoria();
        Caso a = Caso.abrir(decisaoComScore("a", 35), T0);

        assertThat(repositorio.substituir(a, a.aprovar("revisor-demo-01", "conferido", T0))).isFalse();
        assertThat(repositorio.todos()).isEmpty();
    }

    @Test
    void relogioDoSistemaLeOClockInjetado() {
        assertThat(new RelogioDoSistema(Clock.fixed(T0, ZoneOffset.UTC)).agora()).isEqualTo(T0);
    }
}
