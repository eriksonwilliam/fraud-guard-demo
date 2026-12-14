package dev.eriksonwilliam.fraudguard.infrastructure.observabilidade;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisao;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import dev.eriksonwilliam.fraudguard.application.MotivoDeRecusa;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/** Cada aviso vira uma linha de log com os campos combinados e um incremento de métrica, sem texto livre. */
class TelemetriaEmLogEMetricasTest {

    private static final String JUSTIFICATIVA = "justificativa que não pode ir para o log";

    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final TelemetriaEmLogEMetricas telemetria = new TelemetriaEmLogEMetricas(metricas);
    private final Logger logger = (Logger) LoggerFactory.getLogger(TelemetriaEmLogEMetricas.class);
    private final ListAppender<ILoggingEvent> linhas = new ListAppender<>();

    @BeforeEach
    void capturarLog() {
        linhas.start();
        logger.addAppender(linhas);
    }

    @AfterEach
    void soltarLog() {
        logger.detachAppender(linhas);
    }

    @Test
    void transacaoAvaliadaContaDecisaoRegrasEDuracao() {
        Decisao decisao = decisao("tx-1", Map.of("R01", 20, "R03", 15));

        telemetria.transacaoAvaliada(decisao, Duration.ofMillis(7));

        assertThat(metricas.get(TelemetriaEmLogEMetricas.DECISOES)
                .tags("resultado", "COM_ALERTA", "faixa", "MEDIO").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.REGRAS_ACIONADAS).tag("regra", "R01").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.REGRAS_ACIONADAS).tag("regra", "R03").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.DURACAO_DA_AVALIACAO).timer().totalTime(TimeUnit.MILLISECONDS))
                .isEqualTo(7);
        assertThat(campos(unica(Level.INFO))).containsExactlyEntriesOf(ordenado(
                "evento", "transacao_avaliada", "transacaoId", "tx-1", "contaId", "conta-teste",
                "resultado", "COM_ALERTA", "score", "35", "faixa", "MEDIO", "regrasAcionadas", "R01,R03",
                "versaoDasRegras", "1", "versaoDoModeloDeScore", "1", "duracaoMs", "7"));
        // Nem o valor em centavos nem a explicação do score entram no log.
        assertThat(linhas.list.getFirst().getFormattedMessage()).isEqualTo("transação avaliada");
    }

    @Test
    void casoAbertoERevisadoSemAJustificativa() {
        Caso aberto = Caso.abrir(decisao("tx-1", Map.of("R01", 75)), T0);
        Caso escalado = aberto.escalar(revisor("revisor-demo-01"), JUSTIFICATIVA, T0.plusSeconds(60));
        Caso aprovado = escalado.aprovar(admin("admin-demo-01"), JUSTIFICATIVA, T0.plusSeconds(120));

        telemetria.casoAberto(aberto);
        telemetria.casoRevisado(escalado);
        telemetria.casoRevisado(aprovado);

        assertThat(metricas.get(TelemetriaEmLogEMetricas.CASOS_ABERTOS).tag("faixa", "ALTO").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.REVISOES)
                .tags("acao", "ESCALAR", "estado", "ESCALADO").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.REVISOES)
                .tags("acao", "APROVAR", "estado", "APROVADO").counter().count()).isEqualTo(1);
        assertThat(linhas.list).extracting(ILoggingEvent::getLevel).containsOnly(Level.INFO);
        assertThat(campos(linhas.list.get(0))).containsExactlyEntriesOf(ordenado(
                "evento", "caso_aberto", "casoId", "caso-tx-1", "transacaoId", "tx-1", "faixa", "ALTO", "estado", "PENDENTE"));
        assertThat(campos(linhas.list.get(2))).containsExactlyEntriesOf(ordenado(
                "evento", "caso_revisado", "casoId", "caso-tx-1", "acao", "APROVAR", "estado", "APROVADO",
                "autor", "admin-demo-01", "versao", "3"));
        assertSemTextoLivre();
    }

    @Test
    void contencaoAlteradaSemAJustificativa() {
        Contencao aplicada = Contencao.aplicarEm("conta-1", admin("admin-demo-01"), JUSTIFICATIVA, T0);
        Contencao revertida = aplicada.reverter(admin("admin-demo-01"), JUSTIFICATIVA, T0.plusSeconds(60));

        telemetria.contencaoAlterada(aplicada);
        telemetria.contencaoAlterada(revertida);

        assertThat(metricas.get(TelemetriaEmLogEMetricas.CONTENCOES).tag("acao", "APLICAR").counter().count()).isEqualTo(1);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.CONTENCOES).tag("acao", "REVERTER").counter().count()).isEqualTo(1);
        assertThat(campos(linhas.list.get(1))).containsExactlyEntriesOf(ordenado(
                "evento", "contencao_alterada", "contaId", "conta-1", "acao", "REVERTER", "ativa", "false",
                "autor", "admin-demo-01", "papel", "ADMIN", "versao", "2"));
        assertSemTextoLivre();
    }

    @Test
    void requisicaoRecusadaEAvisoComOMotivo() {
        for (MotivoDeRecusa motivo : MotivoDeRecusa.values()) {
            telemetria.requisicaoRecusada(motivo);
        }
        telemetria.requisicaoRecusada(MotivoDeRecusa.NAO_AUTENTICADO);

        assertThat(metricas.get(TelemetriaEmLogEMetricas.RECUSAS).tag("motivo", "NAO_AUTENTICADO").counter().count())
                .isEqualTo(2);
        assertThat(metricas.get(TelemetriaEmLogEMetricas.RECUSAS).tag("motivo", "LIMITE_EXCEDIDO").counter().count())
                .isEqualTo(1);
        assertThat(linhas.list).extracting(ILoggingEvent::getLevel).containsOnly(Level.WARN);
        assertThat(campos(linhas.list.getFirst())).containsExactlyEntriesOf(ordenado(
                "evento", "requisicao_recusada", "motivo", "NAO_AUTENTICADO"));
    }

    private ILoggingEvent unica(Level nivel) {
        assertThat(linhas.list).singleElement().extracting(ILoggingEvent::getLevel).isEqualTo(nivel);
        return linhas.list.getFirst();
    }

    private void assertSemTextoLivre() {
        for (ILoggingEvent linha : linhas.list) {
            assertThat(linha.getFormattedMessage()).doesNotContain(JUSTIFICATIVA);
            assertThat(campos(linha).values()).doesNotContain(JUSTIFICATIVA);
        }
    }

    private static Map<String, String> campos(ILoggingEvent linha) {
        Map<String, String> campos = new LinkedHashMap<>();
        linha.getKeyValuePairs().forEach(par -> campos.put(par.key, String.valueOf(par.value)));
        return campos;
    }

    private static Map<String, String> ordenado(String... chavesEValores) {
        Map<String, String> mapa = new LinkedHashMap<>();
        for (int i = 0; i < chavesEValores.length; i += 2) {
            mapa.put(chavesEValores[i], chavesEValores[i + 1]);
        }
        return mapa;
    }
}
