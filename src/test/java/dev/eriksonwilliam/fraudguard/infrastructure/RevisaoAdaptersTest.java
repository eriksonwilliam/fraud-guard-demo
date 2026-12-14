package dev.eriksonwilliam.fraudguard.infrastructure;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeCasosEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeContencoesEmMemoria;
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
        Caso aAprovado = a.aprovar(revisor("revisor-demo-01"), "conferido", T0);
        Caso aRecusado = a.recusar(revisor("revisor-demo-02"), "fraude", T0);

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

        assertThat(repositorio.substituir(a, a.aprovar(revisor("revisor-demo-01"), "conferido", T0))).isFalse();
        assertThat(repositorio.todos()).isEmpty();
    }

    @Test
    void contencoesCriamUmaVezPorContaESoTrocamAVersaoLida() {
        RepositorioDeContencoesEmMemoria repositorio = new RepositorioDeContencoesEmMemoria();
        Usuario admin = admin("admin-demo-01");
        Contencao primeira = Contencao.aplicarEm("conta-1", admin, "suspeita", T0);
        Contencao outra = Contencao.aplicarEm("conta-2", admin, "suspeita", T0);
        Contencao revertida = primeira.reverter(admin, "conferido", T0);

        assertThat(repositorio.criarSeAusente(primeira)).isTrue();
        assertThat(repositorio.criarSeAusente(Contencao.aplicarEm("conta-1", admin, "concorrente", T0))).isFalse();
        assertThat(repositorio.criarSeAusente(outra)).isTrue();
        assertThat(repositorio.substituir(primeira, revertida)).isTrue();
        assertThat(repositorio.substituir(primeira, primeira.reverter(admin, "atrasado", T0))).isFalse();
        assertThat(repositorio.substituir(Contencao.aplicarEm("conta-3", admin, "j", T0), revertida)).isFalse();

        assertThat(repositorio.todas()).containsExactly(revertida, outra);
        assertThat(repositorio.daConta("conta-1")).contains(revertida);
        assertThat(repositorio.daConta("conta-nenhuma")).isEmpty();
    }

    @Test
    void relogioDoSistemaLeOClockInjetado() {
        assertThat(new RelogioDoSistema(Clock.fixed(T0, ZoneOffset.UTC)).agora()).isEqualTo(T0);
    }
}
