package dev.eriksonwilliam.fraudguard;

import static dev.eriksonwilliam.fraudguard.Exemplos.admin;
import static dev.eriksonwilliam.fraudguard.Exemplos.revisor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.ConsultarCasos;
import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.application.RepositorioDeCasos;
import dev.eriksonwilliam.fraudguard.application.RevisarCaso;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.revisao.AcaoDeRevisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.EstadoDoCaso;
import dev.eriksonwilliam.fraudguard.domain.revisao.RegistroDeRevisao;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Demonstração de ponta a ponta com a aplicação montada pelo Spring: os casos
 * fictícios passam pela avaliação, o evento encaminha os de risco MÉDIO e ALTO
 * para a fila, e revisores fictícios agem sobre eles.
 *
 * <p>Histórico, decisões e casos ficam em memória no contexto Spring. Cada
 * método recebe um contexto novo ({@code AFTER_EACH_TEST_METHOD}), para que um
 * não herde o estado do outro nem de outro teste integrado.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RevisaoIntegradaTest {

    @Autowired
    private AvaliarTransacao avaliar;

    @Autowired
    private HistoricoDeTransacoes historico;

    @Autowired
    private ConsultarCasos consulta;

    @Autowired
    private RevisarCaso revisar;

    @Autowired
    private RepositorioDeCasos casos;

    @Test
    void casosDeDemonstracaoDaAvaliacaoAteARevisao() {
        avaliarTodosOsCasosDeDemonstracao();

        // varios-motivos (75, ALTO), valor-alto (35, MÉDIO), pais-novo-de-madrugada (30, MÉDIO).
        assertThat(consulta.fila()).extracting(Caso::id)
                .containsExactly("caso-demo-07", "caso-demo-02", "caso-demo-09");

        Caso detalhe = consulta.detalhe("caso-demo-07");
        assertThat(detalhe.decisao().score().valor()).isEqualTo(75);
        assertThat(detalhe.decisao().avaliacao().acionadas()).hasSize(4);
        assertThat(detalhe.trilha().getFirst().justificativa()).contains(detalhe.decisao().score().explicacao());

        revisar.escalar("caso-demo-09", revisor("revisor-demo-01"), "país novo de madrugada, quero segunda opinião");
        assertThat(consulta.fila()).extracting(Caso::id)
                .containsExactly("caso-demo-09", "caso-demo-07", "caso-demo-02");

        revisar.recusar("caso-demo-07", revisor("revisor-demo-01"), "quatro sinais combinados, fraude fictícia confirmada");
        revisar.aprovar("caso-demo-02", revisor("revisor-demo-01"), "compra de eletrônico conferida com o titular fictício");
        revisar.aprovar("caso-demo-09", admin("admin-demo-01"), "viagem do titular fictício confirmada");

        assertThat(consulta.fila()).isEmpty();
        Caso concluido = consulta.detalhe("caso-demo-09");
        assertThat(concluido.estado()).isEqualTo(EstadoDoCaso.APROVADO);
        assertThat(concluido.trilha()).extracting(RegistroDeRevisao::acao, RegistroDeRevisao::autor).containsExactly(
                tuple(AcaoDeRevisao.ABRIR, Caso.SISTEMA),
                tuple(AcaoDeRevisao.ESCALAR, "revisor-demo-01"),
                tuple(AcaoDeRevisao.APROVAR, "admin-demo-01"));
    }

    @Test
    void reavaliarNaoDuplicaCasoNemMexeNaTrilha() {
        avaliarTodosOsCasosDeDemonstracao();
        CasosDeDemonstracao.Caso valorAlto = CasosDeDemonstracao.todos().stream()
                .filter(caso -> caso.nome().equals("valor-alto")).findFirst().orElseThrow();
        Caso antes = consulta.detalhe("caso-demo-02");

        avaliar.executar(valorAlto.transacao());

        assertThat(consulta.detalhe("caso-demo-02")).isEqualTo(antes);
        assertThat(casos.todos()).hasSize(3);
    }

    @Test
    void reavaliarDepoisDeAprovadoOuRecusadoNaoReabreOCaso() {
        avaliarTodosOsCasosDeDemonstracao();
        Caso recusado = revisar.recusar("caso-demo-07", revisor("revisor-demo-01"), "fraude fictícia confirmada");
        Caso aprovado = revisar.aprovar("caso-demo-02", revisor("revisor-demo-01"), "titular fictício confirmou");

        for (CasosDeDemonstracao.Caso caso : CasosDeDemonstracao.todos()) {
            avaliar.executar(caso.transacao());
        }

        assertThat(consulta.detalhe("caso-demo-07")).isEqualTo(recusado);
        assertThat(consulta.detalhe("caso-demo-02")).isEqualTo(aprovado);
        assertThat(consulta.fila()).extracting(Caso::id).containsExactly("caso-demo-09");
        assertThat(casos.todos()).hasSize(3);
    }

    private void avaliarTodosOsCasosDeDemonstracao() {
        for (CasosDeDemonstracao.Caso caso : CasosDeDemonstracao.todos()) {
            for (Transacao anterior : caso.historico().transacoes()) {
                historico.registrar(anterior);
            }
            avaliar.executar(caso.transacao());
        }
    }
}
