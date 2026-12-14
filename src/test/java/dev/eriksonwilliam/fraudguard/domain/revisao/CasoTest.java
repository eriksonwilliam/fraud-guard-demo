package dev.eriksonwilliam.fraudguard.domain.revisao;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.analista;
import static dev.eriksonwilliam.fraudguard.Exemplos.decisaoComScore;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CasoTest {

    private static final Instant T1 = T0.plusSeconds(60);
    private static final Instant T2 = T0.plusSeconds(120);

    private final Decisao media = decisaoComScore("tx-1", 35);
    private final Caso aberto = Caso.abrir(media, T0);

    @Test
    void abrirRegistraASaidaDoSistemaComAExplicacaoDoScore() {
        assertThat(aberto.id()).isEqualTo("caso-tx-1");
        assertThat(aberto.estado()).isEqualTo(EstadoDoCaso.PENDENTE);
        assertThat(aberto.abertoEm()).isEqualTo(T0);
        assertThat(aberto.decisao()).isEqualTo(media);
        assertThat(aberto.trilha()).containsExactly(new RegistroDeRevisao(AcaoDeRevisao.ABRIR, Caso.SISTEMA,
                "Encaminhado para revisão. " + media.score().explicacao(), T0, EstadoDoCaso.PENDENTE));
    }

    @Test
    void soMedioEAltoVaoParaRevisao() {
        assertThat(Caso.exigeRevisao(decisaoComScore("a", 29))).isFalse();
        assertThat(Caso.exigeRevisao(decisaoComScore("b", 30))).isTrue();
        assertThat(Caso.exigeRevisao(decisaoComScore("c", 60))).isTrue();
        recusa(() -> Caso.abrir(decisaoComScore("tx-baixo", 29), T0),
                "decisão da transação tx-baixo na faixa BAIXO não vai para revisão");
        recusa(() -> Caso.abrir(null, T0), "decisão é obrigatório");
    }

    @Test
    void aprovarERecusarConcluemOCasoComTrilhaQueSoCresce() {
        Caso aprovado = aberto.aprovar(revisor("revisor-demo-01"), "compra conferida com o titular fictício", T1);
        Caso recusado = aberto.recusar(revisor("revisor-demo-01"), "padrão de fraude confirmado", T1);

        assertThat(aprovado.estado()).isEqualTo(EstadoDoCaso.APROVADO);
        assertThat(recusado.estado()).isEqualTo(EstadoDoCaso.RECUSADO);
        assertThat(aprovado.trilha()).hasSize(2).startsWith(aberto.trilha().getFirst());
        assertThat(aprovado.trilha().getLast()).isEqualTo(new RegistroDeRevisao(AcaoDeRevisao.APROVAR,
                "revisor-demo-01", "compra conferida com o titular fictício", T1, EstadoDoCaso.APROVADO));
        assertThat(aberto.trilha()).hasSize(1);
    }

    @Test
    void casoEscaladoSoAdminConclui() {
        Caso escalado = aberto.escalar(revisor("revisor-demo-01"), "valor fora da minha alçada", T1);

        assertThat(escalado.estado()).isEqualTo(EstadoDoCaso.ESCALADO);
        Caso concluido = escalado.recusar(admin("admin-demo-01"), "recusado após análise", T2);
        assertThat(concluido.trilha()).extracting(RegistroDeRevisao::acao)
                .containsExactly(AcaoDeRevisao.ABRIR, AcaoDeRevisao.ESCALAR, AcaoDeRevisao.RECUSAR);
        assertThat(escalado.aprovar(admin("admin-demo-01"), "aprovado após análise", T2).estado())
                .isEqualTo(EstadoDoCaso.APROVADO);
        for (ThrowingCallable revisorConcluindo : List.<ThrowingCallable>of(
                () -> escalado.aprovar(revisor("revisor-demo-02"), "aprovado", T2),
                () -> escalado.recusar(revisor("revisor-demo-02"), "recusado", T2))) {
            assertThatThrownBy(revisorConcluindo).isInstanceOf(ErroDeAutorizacao.class)
                    .hasMessage("caso caso-tx-1 está ESCALADO e só ADMIN o conclui");
        }
    }

    @Test
    void analistaNaoRevisaEAdminRevisaTambemCasoPendente() {
        for (ThrowingCallable analistaAgindo : List.<ThrowingCallable>of(
                () -> aberto.aprovar(analista("analista-demo-01"), "j", T1),
                () -> aberto.recusar(analista("analista-demo-01"), "j", T1),
                () -> aberto.escalar(analista("analista-demo-01"), "j", T1))) {
            assertThatThrownBy(analistaAgindo).isInstanceOf(ErroDeAutorizacao.class)
                    .hasMessage("papel ANALISTA não revisa casos");
        }

        Caso aprovado = aberto.aprovar(admin("admin-demo-01"), "conferido", T1);
        assertThat(aprovado.trilha().getLast().autor()).isEqualTo("admin-demo-01");
        assertThat(aberto.escalar(admin("admin-demo-01"), "j", T1).estado()).isEqualTo(EstadoDoCaso.ESCALADO);
    }

    @Test
    void conflitoDeEstadoVemAntesDaAutorizacao() {
        Caso aprovado = aberto.aprovar(revisor("r"), "j", T1);

        conflito(() -> aprovado.aprovar(analista("analista-demo-01"), "j", T2),
                "caso caso-tx-1 está APROVADO e não aceita APROVAR");
    }

    @Test
    void acaoIncompativelComOEstadoEConflito() {
        Caso escalado = aberto.escalar(revisor("r"), "j", T1);
        Caso aprovado = aberto.aprovar(revisor("r"), "j", T1);
        Caso recusado = aberto.recusar(revisor("r"), "j", T1);

        conflito(() -> escalado.escalar(revisor("r"), "j", T2), "caso caso-tx-1 está ESCALADO e não aceita ESCALAR");
        for (Caso concluido : List.of(aprovado, recusado)) {
            conflito(() -> concluido.aprovar(revisor("r"), "j", T2),
                    "caso caso-tx-1 está " + concluido.estado() + " e não aceita APROVAR");
            conflito(() -> concluido.recusar(revisor("r"), "j", T2),
                    "caso caso-tx-1 está " + concluido.estado() + " e não aceita RECUSAR");
            conflito(() -> concluido.escalar(revisor("r"), "j", T2),
                    "caso caso-tx-1 está " + concluido.estado() + " e não aceita ESCALAR");
        }
    }

    @Test
    void tabelaDeTransicoesCompleta() {
        Map<EstadoDoCaso, List<AcaoDeRevisao>> aceitas = Map.of(
                EstadoDoCaso.PENDENTE, List.of(AcaoDeRevisao.APROVAR, AcaoDeRevisao.RECUSAR, AcaoDeRevisao.ESCALAR),
                EstadoDoCaso.ESCALADO, List.of(AcaoDeRevisao.APROVAR, AcaoDeRevisao.RECUSAR),
                EstadoDoCaso.APROVADO, List.of(),
                EstadoDoCaso.RECUSADO, List.of());

        for (EstadoDoCaso estado : EstadoDoCaso.values()) {
            for (AcaoDeRevisao acao : AcaoDeRevisao.values()) {
                assertThat(estado.aceita(acao)).as(estado + " aceita " + acao).isEqualTo(aceitas.get(estado).contains(acao));
            }
        }
        assertThat(EstadoDoCaso.PENDENTE.naFila()).isTrue();
        assertThat(EstadoDoCaso.ESCALADO.naFila()).isTrue();
        assertThat(EstadoDoCaso.APROVADO.naFila()).isFalse();
        assertThat(EstadoDoCaso.RECUSADO.naFila()).isFalse();
    }

    @Test
    void justificativaERevisorSaoObrigatoriosEmTodaAcao() {
        recusa(() -> aberto.aprovar(revisor("r"), " ", T1), "justificativa para aprovar o caso caso-tx-1 é obrigatório");
        recusa(() -> aberto.recusar(revisor("r"), "", T1), "justificativa para recusar o caso caso-tx-1 é obrigatório");
        recusa(() -> aberto.escalar(revisor("r"), null, T1), "justificativa para escalar o caso caso-tx-1 é obrigatório");
        recusa(() -> aberto.aprovar(null, "j", T1), "revisor é obrigatório");
        recusa(() -> aberto.aprovar(revisor("r"), "j", null), "instante da ação é obrigatório");
    }

    @Test
    void justificativaEmBrancoNaoMudaOCaso() {
        recusa(() -> aberto.aprovar(revisor("r"), "   ", T1), "justificativa para aprovar o caso caso-tx-1 é obrigatório");

        assertThat(aberto.estado()).isEqualTo(EstadoDoCaso.PENDENTE);
        assertThat(aberto.trilha()).hasSize(1);
    }

    @Test
    void instanteNaoPodeVoltarNoTempo() {
        recusa(() -> aberto.aprovar(revisor("r"), "j", T0.minusSeconds(1)),
                "instante da ação no caso caso-tx-1 é anterior ao último registro da trilha");
        assertThat(aberto.aprovar(revisor("r"), "j", T0).trilha().getLast().em()).isEqualTo(T0);
    }

    @Test
    void trilhaEImutavel() {
        assertThatThrownBy(() -> aberto.trilha().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void construtorProtegeAsInvariantes() {
        List<RegistroDeRevisao> trilha = aberto.trilha();
        RegistroDeRevisao semAbertura = new RegistroDeRevisao(AcaoDeRevisao.APROVAR, "r", "j", T0, EstadoDoCaso.APROVADO);

        recusa(() -> new Caso("caso-tx-1", null, trilha), "decisão do caso é obrigatório");
        recusa(() -> new Caso("caso-outro", media, trilha), "id do caso deve ser caso-tx-1, veio caso-outro");
        recusa(() -> new Caso("caso-tx-1", media, null), "trilha do caso caso-tx-1 é obrigatório");
        recusa(() -> new Caso("caso-tx-1", media, List.of()), "a trilha do caso caso-tx-1 deve começar pela abertura");
        recusa(() -> new Caso("caso-tx-1", media, List.of(semAbertura)),
                "a trilha do caso caso-tx-1 deve começar pela abertura");
    }

    @Test
    void registroDeRevisaoExigeTodosOsCampos() {
        recusa(() -> new RegistroDeRevisao(null, "a", "j", T0, EstadoDoCaso.PENDENTE), "ação da revisão é obrigatório");
        recusa(() -> new RegistroDeRevisao(AcaoDeRevisao.APROVAR, "", "j", T0, EstadoDoCaso.APROVADO),
                "autor da ação APROVAR é obrigatório");
        recusa(() -> new RegistroDeRevisao(AcaoDeRevisao.APROVAR, "a", " ", T0, EstadoDoCaso.APROVADO),
                "justificativa da ação APROVAR é obrigatório");
        recusa(() -> new RegistroDeRevisao(AcaoDeRevisao.APROVAR, "a", "j", null, EstadoDoCaso.APROVADO),
                "instante da ação APROVAR é obrigatório");
        recusa(() -> new RegistroDeRevisao(AcaoDeRevisao.APROVAR, "a", "j", T0, null),
                "estado resultante da ação APROVAR é obrigatório");
    }

    private static void recusa(ThrowingCallable chamada, String mensagem) {
        assertThatThrownBy(chamada).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }

    private static void conflito(ThrowingCallable chamada, String mensagem) {
        assertThatThrownBy(chamada).isInstanceOf(ErroDeConflito.class).hasMessage(mensagem);
    }
}
