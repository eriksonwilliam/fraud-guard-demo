package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.AcaoDeRevisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.EstadoDoCaso;
import dev.eriksonwilliam.fraudguard.domain.revisao.RegistroDeRevisao;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeDecisoesEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RepositorioDeCasosEmMemoria;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Os casos de uso da revisão humana sobre adapters em memória e um relógio que avança um minuto por leitura. */
class RevisaoHumanaTest {

    /** Relógio de teste: cada leitura devolve um minuto depois da anterior. */
    static final class RelogioQueAvanca implements Relogio {
        private Instant atual = T0;

        @Override
        public Instant agora() {
            atual = atual.plusSeconds(60);
            return atual;
        }
    }

    private final RegistroDeDecisoesEmMemoria decisoes = new RegistroDeDecisoesEmMemoria();
    private final RepositorioDeCasosEmMemoria casos = new RepositorioDeCasosEmMemoria();
    private final RelogioQueAvanca relogio = new RelogioQueAvanca();
    private final TelemetriaGravada telemetria = new TelemetriaGravada();
    private final AbrirCaso abrir = new AbrirCaso(decisoes, casos, relogio, telemetria);
    private final ConsultarCasos consulta = new ConsultarCasos(casos);
    private final RevisarCaso revisar = new RevisarCaso(consulta, casos, relogio, telemetria);

    @Test
    void decisaoMediaOuAltaAbreCasoNaFila() {
        decisoes.registrar(decisaoComScore("tx-medio", 35));
        decisoes.registrar(decisaoComScore("tx-alto", 75));

        Caso medio = abrir.executar("tx-medio").orElseThrow();
        Caso alto = abrir.executar("tx-alto").orElseThrow();

        assertThat(medio.abertoEm()).isEqualTo(T0.plusSeconds(60));
        assertThat(consulta.fila()).containsExactly(alto, medio);
    }

    @Test
    void decisaoBaixaNaoAbreCaso() {
        decisoes.registrar(decisaoComScore("tx-baixo", 29));

        assertThat(abrir.executar("tx-baixo")).isEmpty();
        assertThat(casos.todos()).isEmpty();
        assertThat(telemetria.avisos()).isEmpty();
    }

    @Test
    void abrirEIdempotenteEUsaADecisaoQueAbriuOCaso() {
        Decisao original = decisaoComScore("tx-1", 35);
        decisoes.registrar(original);
        Caso primeiro = abrir.executar("tx-1").orElseThrow();
        decisoes.registrar(decisaoComScore("tx-1", 80));

        Optional<Caso> segundo = abrir.executar("tx-1");

        assertThat(segundo).contains(primeiro);
        assertThat(consulta.detalhe("caso-tx-1").decisao()).isEqualTo(original);
        assertThat(casos.todos()).hasSize(1);
        assertThat(telemetria.avisos()).containsExactly("aberto caso-tx-1");
    }

    @Test
    void usaADecisaoMaisRecenteQuandoAindaNaoHaCaso() {
        decisoes.registrar(decisaoComScore("tx-1", 10));
        decisoes.registrar(decisaoComScore("tx-1", 45));

        assertThat(abrir.executar("tx-1")).hasValueSatisfying(caso -> assertThat(caso.decisao().score().valor()).isEqualTo(45));
    }

    @Test
    void transacaoSemDecisaoOuSemIdEErro() {
        assertThatThrownBy(() -> abrir.executar("tx-fantasma"))
                .isInstanceOf(NaoEncontrado.class).hasMessage("nenhuma decisão para a transação tx-fantasma");
        assertThatThrownBy(() -> abrir.executar(" "))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transação é obrigatório");
    }

    @Test
    void casoRevisadoSaiDaFilaEMantemATrilha() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");

        Caso aprovado = revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), "titular fictício confirmou a compra");

        assertThat(consulta.fila()).isEmpty();
        assertThat(consulta.detalhe("caso-tx-1")).isEqualTo(aprovado);
        assertThat(aprovado.trilha()).extracting(RegistroDeRevisao::acao)
                .containsExactly(AcaoDeRevisao.ABRIR, AcaoDeRevisao.APROVAR);
        assertThat(aprovado.trilha().getLast().em()).isEqualTo(T0.plusSeconds(120));
    }

    @Test
    void escalarLevaOCasoAoTopoDaFilaERecusarConclui() {
        decisoes.registrar(decisaoComScore("tx-medio", 35));
        decisoes.registrar(decisaoComScore("tx-alto", 75));
        abrir.executar("tx-medio");
        abrir.executar("tx-alto");

        revisar.escalar("caso-tx-medio", revisor("revisor-demo-01"), "padrão novo, quero segunda opinião");

        assertThat(consulta.fila()).extracting(Caso::id).containsExactly("caso-tx-medio", "caso-tx-alto");
        Caso recusado = revisar.recusar("caso-tx-medio", admin("admin-demo-01"), "fraude confirmada na segunda análise");
        assertThat(recusado.estado()).isEqualTo(EstadoDoCaso.RECUSADO);
        assertThat(consulta.fila()).extracting(Caso::id).containsExactly("caso-tx-alto");
        assertThat(telemetria.avisos()).containsExactly("aberto caso-tx-medio", "aberto caso-tx-alto",
                "revisado caso-tx-medio ESCALADO", "revisado caso-tx-medio RECUSADO");
    }

    @Test
    void casoConcluidoNaoAceitaNovaAcaoEAFalhaNaoAlteraOGuardado() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");
        Caso recusado = revisar.recusar("caso-tx-1", revisor("revisor-demo-01"), "fraude");

        assertThatThrownBy(() -> revisar.aprovar("caso-tx-1", revisor("revisor-demo-02"), "mudei de ideia"))
                .isInstanceOf(ErroDeConflito.class);
        assertThatThrownBy(() -> revisar.recusar("caso-tx-1", revisor("revisor-demo-02"), "de novo"))
                .isInstanceOf(ErroDeConflito.class);
        assertThatThrownBy(() -> revisar.escalar("caso-tx-1", revisor("revisor-demo-02"), "de novo"))
                .isInstanceOf(ErroDeConflito.class);
        assertThat(consulta.detalhe("caso-tx-1")).isEqualTo(recusado);
        assertThat(telemetria.avisos()).containsExactly("aberto caso-tx-1", "revisado caso-tx-1 RECUSADO");
    }

    @Test
    void justificativaVaziaNaoConcluiARevisao() {
        decisoes.registrar(decisaoComScore("tx-1", 35));
        abrir.executar("tx-1");

        assertThatThrownBy(() -> revisar.aprovar("caso-tx-1", revisor("revisor-demo-01"), ""))
                .isInstanceOf(ErroDeValidacao.class);

        assertThat(consulta.fila()).extracting(Caso::id).containsExactly("caso-tx-1");
        assertThat(consulta.detalhe("caso-tx-1").trilha()).hasSize(1);
    }

    @Test
    void casoInexistenteOuSemId() {
        assertThatThrownBy(() -> consulta.detalhe("caso-nenhum"))
                .isInstanceOf(NaoEncontrado.class).hasMessage("caso caso-nenhum não encontrado");
        assertThatThrownBy(() -> revisar.aprovar("caso-nenhum", revisor("r"), "j")).isInstanceOf(NaoEncontrado.class);
        assertThatThrownBy(() -> consulta.detalhe(null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("caso é obrigatório");
    }
}
