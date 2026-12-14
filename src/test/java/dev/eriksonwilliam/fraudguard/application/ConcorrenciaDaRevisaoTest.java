package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.revisao.AcaoDeRevisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.EstadoDoCaso;
import dev.eriksonwilliam.fraudguard.domain.revisao.RegistroDeRevisao;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeDecisoesEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeCasosEmMemoria;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Abertura duplicada e revisões simultâneas.
 *
 * <p>Os testes de intercalação são determinísticos sem threads: o repositório
 * de teste executa a ação concorrente exatamente entre a leitura e a gravação
 * da ação em curso, que é a janela onde a corrida acontece. Os testes com
 * threads reais disputam o mesmo caso e verificam um resultado que não depende
 * do escalonamento: uma transição só, e todas as outras em conflito.
 */
class ConcorrenciaDaRevisaoTest {

    /** Repositório em memória que roda, uma única vez, uma ação concorrente logo antes da próxima escrita. */
    static final class RepositorioQueIntercala implements RepositorioDeCasos {
        private final RepositorioDeCasosEmMemoria guardados = new RepositorioDeCasosEmMemoria();
        private Runnable antesDaProximaEscrita;

        void intercalar(Runnable concorrente) {
            antesDaProximaEscrita = concorrente;
        }

        private void rodarConcorrente() {
            Runnable concorrente = antesDaProximaEscrita;
            antesDaProximaEscrita = null;
            if (concorrente != null) {
                concorrente.run();
            }
        }

        @Override
        public Caso abrirSeAusente(Caso novo) {
            rodarConcorrente();
            return guardados.abrirSeAusente(novo);
        }

        @Override
        public boolean substituir(Caso lido, Caso revisado) {
            rodarConcorrente();
            return guardados.substituir(lido, revisado);
        }

        @Override
        public Optional<Caso> porId(String casoId) {
            return guardados.porId(casoId);
        }

        @Override
        public List<Caso> todos() {
            return guardados.todos();
        }
    }

    private static final int CONCORRENTES = 8;
    private static final int RODADAS = 50;

    private final RegistroDeDecisoesEmMemoria decisoes = new RegistroDeDecisoesEmMemoria();
    private final RepositorioQueIntercala casos = new RepositorioQueIntercala();
    private final Relogio relogio = new RevisaoHumanaTest.RelogioQueAvanca();
    private final TelemetriaGravada telemetria = new TelemetriaGravada();
    private final AbrirCaso abrir = new AbrirCaso(decisoes, casos, relogio, telemetria);
    private final ConsultarCasos consulta = new ConsultarCasos(casos);
    private final RevisarCaso revisar = new RevisarCaso(consulta, casos, relogio, telemetria);

    @Test
    void aberturaConcorrenteDaMesmaTransacaoGuardaUmCasoSoEDevolveOMesmoAosDois() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        List<Caso> doConcorrente = new ArrayList<>();
        casos.intercalar(() -> doConcorrente.add(abrir.executar("tx-1").orElseThrow()));

        Caso devolvido = abrir.executar("tx-1").orElseThrow();

        assertThat(devolvido).isEqualTo(doConcorrente.getFirst());
        assertThat(casos.todos()).containsExactly(devolvido);
        assertThat(devolvido.trilha()).extracting(RegistroDeRevisao::acao).containsExactly(AcaoDeRevisao.ABRIR);
        assertThat(telemetria.avisos()).containsExactly("aberto caso-tx-1");
    }

    @Test
    void revisaoQuePerdeACorridaEConflitoENaoGravaNada() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");
        casos.intercalar(() -> revisar.recusar("caso-tx-1", revisor("revisor-demo-02"), "fraude confirmada"));

        assertThatThrownBy(() -> revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), "titular confirmou"))
                .isInstanceOf(ErroDeConflito.class)
                .hasMessage("caso caso-tx-1 foi alterado por outra revisão enquanto esta era decidida");

        Caso guardado = consulta.detalhe("caso-tx-1");
        assertThat(guardado.estado()).isEqualTo(EstadoDoCaso.RECUSADO);
        assertThat(guardado.trilha()).extracting(RegistroDeRevisao::autor)
                .containsExactly(Caso.SISTEMA, "revisor-demo-02");
        assertThat(telemetria.avisos()).containsExactly("aberto caso-tx-1", "revisado caso-tx-1 RECUSADO");
    }

    @Test
    void escalarQuePerdeACorridaParaUmaAprovacaoTambemEConflito() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");
        casos.intercalar(() -> revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), "titular confirmou"));

        assertThatThrownBy(() -> revisar.escalar("caso-tx-1", revisor("revisor-demo-02"), "segunda opinião"))
                .isInstanceOf(ErroDeConflito.class);

        assertThat(consulta.detalhe("caso-tx-1").estado()).isEqualTo(EstadoDoCaso.APROVADO);
        assertThat(consulta.fila()).isEmpty();
    }

    @Test
    void reaberturaDepoisDeAprovadoOuRecusadoDevolveOCasoConcluidoSemReabrir() {
        decisoes.registrar(decisaoComScore("tx-aprovada", 35));
        decisoes.registrar(decisaoComScore("tx-recusada", 75));
        abrir.executar("tx-aprovada");
        abrir.executar("tx-recusada");
        Caso aprovado = revisar.aprovar("caso-tx-aprovada", revisor("revisor-demo-01"), "titular confirmou");
        Caso recusado = revisar.recusar("caso-tx-recusada", revisor("revisor-demo-01"), "fraude confirmada");
        decisoes.registrar(decisaoComScore("tx-aprovada", 90));
        decisoes.registrar(decisaoComScore("tx-recusada", 90));

        assertThat(abrir.executar("tx-aprovada")).contains(aprovado);
        assertThat(abrir.executar("tx-recusada")).contains(recusado);
        assertThat(abrir.executar("tx-aprovada")).contains(aprovado);

        assertThat(consulta.fila()).isEmpty();
        assertThat(casos.todos()).containsExactly(aprovado, recusado);
    }

    @Test
    void repetirAAcaoQueConcluiuOCasoEConflitoENaoMexeNaTrilha() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");
        Caso aprovado = revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), "titular confirmou");

        assertThatThrownBy(() -> revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), "titular confirmou"))
                .isInstanceOf(ErroDeConflito.class)
                .hasMessage("caso caso-tx-1 está APROVADO e não aceita APROVAR");

        assertThat(consulta.detalhe("caso-tx-1")).isEqualTo(aprovado);
    }

    @Test
    void aberturasSimultaneasComThreadsGuardamSempreUmCaso() throws Exception {
        for (int rodada = 0; rodada < RODADAS; rodada++) {
            RegistroDeDecisoesEmMemoria decisoesDaRodada = new RegistroDeDecisoesEmMemoria();
            RepositorioDeCasosEmMemoria casosDaRodada = new RepositorioDeCasosEmMemoria();
            decisoesDaRodada.registrar(decisaoComScore("tx-1", 35));
            TelemetriaGravada telemetriaDaRodada = new TelemetriaGravada();
            AbrirCaso abrirDaRodada = new AbrirCaso(decisoesDaRodada, casosDaRodada, () -> T0, telemetriaDaRodada);

            List<Caso> devolvidos = emDisputa(() -> abrirDaRodada.executar("tx-1").orElseThrow()).sucessos();

            assertThat(devolvidos).hasSize(CONCORRENTES);
            assertThat(casosDaRodada.todos()).hasSize(1);
            Caso guardado = casosDaRodada.todos().getFirst();
            assertThat(devolvidos).allSatisfy(caso -> assertThat(caso).isSameAs(guardado));
            assertThat(telemetriaDaRodada.avisos()).containsExactly("aberto caso-tx-1");
        }
    }

    @Test
    void revisoesSimultaneasComThreadsFazemUmaTransicaoEORestoEConflito() throws Exception {
        for (int rodada = 0; rodada < RODADAS; rodada++) {
            RepositorioDeCasosEmMemoria casosDaRodada = new RepositorioDeCasosEmMemoria();
            casosDaRodada.abrirSeAusente(Caso.abrir(decisaoComScore("tx-1", 35), T0));
            TelemetriaGravada telemetriaDaRodada = new TelemetriaGravada();
            RevisarCaso revisarDaRodada = new RevisarCaso(
                    new ConsultarCasos(casosDaRodada), casosDaRodada, () -> T0, telemetriaDaRodada);
            AtomicInteger proximo = new AtomicInteger();

            Disputa disputa = emDisputa(() -> {
                int vez = proximo.getAndIncrement();
                Usuario revisor = revisor("revisor-demo-" + vez);
                return vez % 2 == 0
                        ? revisarDaRodada.aprovar("caso-tx-1", revisor, "titular confirmou")
                        : revisarDaRodada.recusar("caso-tx-1", revisor, "fraude confirmada");
            });

            assertThat(disputa.sucessos()).hasSize(1);
            assertThat(disputa.conflitos()).isEqualTo(CONCORRENTES - 1);
            Caso guardado = casosDaRodada.porId("caso-tx-1").orElseThrow();
            assertThat(guardado).isEqualTo(disputa.sucessos().getFirst());
            assertThat(guardado.trilha()).hasSize(2);
            assertThat(telemetriaDaRodada.avisos()).containsExactly("revisado caso-tx-1 " + guardado.estado());
        }
    }

    record Disputa(List<Caso> sucessos, int conflitos) {}

    /** Larga {@value #CONCORRENTES} threads juntas na mesma ação e separa sucessos de conflitos. */
    private static Disputa emDisputa(Callable<Caso> acao) throws InterruptedException {
        ExecutorService threads = Executors.newFixedThreadPool(CONCORRENTES);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Caso>> resultados = new ArrayList<>();
        for (int i = 0; i < CONCORRENTES; i++) {
            resultados.add(threads.submit(() -> {
                largada.await();
                return acao.call();
            }));
        }
        largada.countDown();
        threads.shutdown();
        assertThat(threads.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        List<Caso> sucessos = new ArrayList<>();
        int conflitos = 0;
        for (Future<Caso> resultado : resultados) {
            try {
                sucessos.add(resultado.get());
            } catch (ExecutionException falha) {
                assertThat(falha.getCause()).isInstanceOf(ErroDeConflito.class);
                conflitos++;
            }
        }
        return new Disputa(sucessos, conflitos);
    }
}
