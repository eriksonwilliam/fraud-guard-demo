package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.historico;
import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class MotorDeRegrasTest {

    private static final Instant MADRUGADA = Instant.parse("2026-12-01T05:00:00Z");

    private static final List<Regra> REGRAS = List.of(
            new ValorAcimaDoLimite("R01", true, 500_000),
            new Velocidade("R02", true, 1, Duration.ofMinutes(10)),
            new HorarioAtipico("R03", true, 4, 8),
            new PaisForaDoHabitual("R04", true),
            new CategoriaDeRisco("R05", true, new TreeSet<>(Set.of("joias"))));

    private final Transacao suspeita = transacao("tx", 900_000, "joias", "PT", MADRUGADA);
    private final HistoricoDaConta historico = historico(transacao("antes", 100, "mercado", "BR", MADRUGADA.minusSeconds(60)));

    @Test
    void registraAsRegrasAcionadasEmOrdemDeIdEAVersao() {
        Avaliacao avaliacao = MotorDeRegras.avaliar(suspeita, historico, new ConjuntoDeRegras(3, REGRAS));

        assertThat(avaliacao.versaoDasRegras()).isEqualTo(3);
        assertThat(avaliacao.transacao()).isEqualTo(suspeita);
        assertThat(avaliacao.acionadas()).extracting(RegraAcionada::regraId)
                .containsExactly("R01", "R02", "R03", "R04", "R05");
        assertThat(avaliacao.resultado()).isEqualTo(Resultado.COM_ALERTA);
    }

    @Test
    void mesmaEntradaProduzSempreAMesmaAvaliacao() {
        ConjuntoDeRegras conjunto = new ConjuntoDeRegras(1, REGRAS);
        Avaliacao primeira = MotorDeRegras.avaliar(suspeita, historico, conjunto);

        for (int i = 0; i < 50; i++) {
            assertThat(MotorDeRegras.avaliar(suspeita, historico, conjunto)).isEqualTo(primeira);
        }
    }

    @Test
    void ordemDasRegrasNoConjuntoNaoAlteraASaida() {
        Avaliacao referencia = MotorDeRegras.avaliar(suspeita, historico, new ConjuntoDeRegras(1, REGRAS));
        Random aleatorio = new Random(42);

        for (int i = 0; i < 20; i++) {
            List<Regra> embaralhadas = new ArrayList<>(REGRAS);
            Collections.shuffle(embaralhadas, aleatorio);
            assertThat(MotorDeRegras.avaliar(suspeita, historico, new ConjuntoDeRegras(1, embaralhadas)))
                    .isEqualTo(referencia);
        }
    }

    @Test
    void regraInativaNaoEAvaliada() {
        ConjuntoDeRegras conjunto = new ConjuntoDeRegras(1, List.of(
                new ValorAcimaDoLimite("R01", false, 1),
                new CategoriaDeRisco("R05", true, new TreeSet<>(Set.of("joias")))));

        assertThat(MotorDeRegras.avaliar(suspeita, historico, conjunto).acionadas())
                .extracting(RegraAcionada::regraId).containsExactly("R05");
    }

    @Test
    void nenhumaRegraAcionadaResultaSemAlerta() {
        Transacao comum = transacao("comum", 1_000, "mercado", "BR", T0);

        Avaliacao avaliacao = MotorDeRegras.avaliar(comum, semHistorico(), new ConjuntoDeRegras(1, REGRAS));

        assertThat(avaliacao.acionadas()).isEmpty();
        assertThat(avaliacao.resultado()).isEqualTo(Resultado.SEM_ALERTA);
    }

    @Test
    void historicoDeOutraContaERecusado() {
        assertThatThrownBy(() -> MotorDeRegras.avaliar(suspeita, HistoricoDaConta.vazio("outra"),
                new ConjuntoDeRegras(1, REGRAS)))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("histórico da conta outra não serve para a transação tx da conta conta-teste");
    }

    @Test
    void entradasSaoObrigatorias() {
        ConjuntoDeRegras conjunto = new ConjuntoDeRegras(1, REGRAS);

        assertThatThrownBy(() -> MotorDeRegras.avaliar(null, historico, conjunto))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transação é obrigatório");
        assertThatThrownBy(() -> MotorDeRegras.avaliar(suspeita, null, conjunto))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("histórico é obrigatório");
        assertThatThrownBy(() -> MotorDeRegras.avaliar(suspeita, historico, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("conjunto de regras é obrigatório");
    }
}
