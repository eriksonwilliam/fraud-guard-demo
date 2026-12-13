package dev.eriksonwilliam.fraudguard.infrastructure.sintetico;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.Regra;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.regras.Resultado;
import dev.eriksonwilliam.fraudguard.domain.score.Contribuicao;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.infrastructure.score.LeitorDeModeloDeScore;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao.Caso;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Decisão esperada de cada caso de demonstração contra as regras v1 e o modelo
 * de score v1. É a mesma tabela do README: se uma mudança no motor ou no score
 * alterar um desfecho, este teste quebra antes de a documentação ficar errada.
 */
class CasosDeDemonstracaoTest {

    private static final ConjuntoDeRegras REGRAS_V1 = new LeitorDeConjuntoDeRegras("regras").ler(1);
    private static final ModeloDeScore MODELO_V1 = new LeitorDeModeloDeScore("score").ler(1);

    record Esperado(List<String> regras, int score, Faixa faixa) {
    }

    private static final Map<String, Esperado> ESPERADO = new LinkedHashMap<>();

    static {
        ESPERADO.put("compra-comum", new Esperado(List.of(), 0, Faixa.BAIXO));
        ESPERADO.put("valor-alto", new Esperado(List.of("R01-valor-acima-do-limite"), 35, Faixa.MEDIO));
        ESPERADO.put("rajada", new Esperado(List.of("R02-velocidade"), 25, Faixa.BAIXO));
        ESPERADO.put("madrugada", new Esperado(List.of("R03-horario-atipico"), 10, Faixa.BAIXO));
        ESPERADO.put("pais-novo", new Esperado(List.of("R04-pais-fora-do-habitual"), 20, Faixa.BAIXO));
        ESPERADO.put("categoria-de-risco", new Esperado(List.of("R05-categoria-de-risco"), 10, Faixa.BAIXO));
        ESPERADO.put("varios-motivos", new Esperado(List.of("R01-valor-acima-do-limite", "R03-horario-atipico",
                "R04-pais-fora-do-habitual", "R05-categoria-de-risco"), 75, Faixa.ALTO));
        ESPERADO.put("primeira-transacao-no-exterior", new Esperado(List.of(), 0, Faixa.BAIXO));
        ESPERADO.put("pais-novo-de-madrugada", new Esperado(
                List.of("R03-horario-atipico", "R04-pais-fora-do-habitual"), 30, Faixa.MEDIO));
    }

    @Test
    void cadaCasoTemAsRegrasOScoreEAFaixaEsperados() {
        Map<String, Esperado> obtido = new LinkedHashMap<>();
        for (Caso caso : CasosDeDemonstracao.todos()) {
            Decisao decisao = decidir(caso.transacao(), caso.historico());
            obtido.put(caso.nome(), new Esperado(
                    decisao.avaliacao().acionadas().stream().map(RegraAcionada::regraId).toList(),
                    decisao.score().valor(),
                    decisao.score().faixa()));
        }

        assertThat(obtido).containsExactlyEntriesOf(ESPERADO);
    }

    @Test
    void casosCobremAsTresFaixasETodasAsRegras() {
        Set<Faixa> faixas = ESPERADO.values().stream().map(Esperado::faixa).collect(Collectors.toSet());
        Set<String> regras = ESPERADO.values().stream().flatMap(e -> e.regras().stream()).collect(Collectors.toSet());

        assertThat(faixas).isEqualTo(EnumSet.allOf(Faixa.class));
        assertThat(regras).containsExactlyInAnyOrderElementsOf(REGRAS_V1.regras().stream().map(Regra::id).toList());
    }

    @Test
    void explicacaoDoCasoComVariosMotivos() {
        Decisao decisao = decidir(caso("varios-motivos"));

        assertThat(decisao.score().contribuicoes()).extracting(Contribuicao::pontos).containsExactly(35, 20, 10, 10);
        assertThat(decisao.score().explicacao()).isEqualTo("Risco ALTO (75/100). Principais motivos:"
                + " Valor acima do limite (+35), País fora do habitual da conta (+20), Horário atípico (+10)."
                + " Mais 1 motivo somando +10.");
        assertThat(decisao.avaliacao().acionadas()).extracting(RegraAcionada::evidencia).containsExactly(
                "R$ 9.900,00 > limite de R$ 5.000,00",
                "05h UTC, dentro da faixa 04h–08h UTC",
                "PT; habituais: BR",
                "categoria joias está na lista de risco");
    }

    @Test
    void explicacaoNoInicioDaFaixaMedia() {
        assertThat(decidir(caso("pais-novo-de-madrugada")).score().explicacao()).isEqualTo(
                "Risco MÉDIO (30/100). Principais motivos: País fora do habitual da conta (+20), Horário atípico (+10).");
    }

    @Test
    void mesmaEntradaDaSempreOMesmoScoreEAMesmaExplicacao() {
        for (Caso caso : CasosDeDemonstracao.todos()) {
            assertThat(decidir(caso)).as(caso.nome()).isEqualTo(decidir(caso));
        }
    }

    /**
     * Propriedades sobre mil transações sintéticas avaliadas em sequência, com o
     * histórico crescendo: a soma das contribuições é o score, o score está na
     * faixa que o modelo atribui, e score zero equivale a nenhum alerta.
     */
    @Test
    void massaSinteticaRespeitaAsPropriedadesDoScore() {
        List<Transacao> massa = new GeradorDeMassaSintetica(2026).gerar(1_000, 30,
                Instant.parse("2026-12-01T00:00:00Z"));
        Map<String, List<Transacao>> porConta = new HashMap<>();
        Set<Faixa> faixas = EnumSet.noneOf(Faixa.class);

        for (Transacao transacao : massa) {
            List<Transacao> anteriores = porConta.computeIfAbsent(transacao.contaId(), conta -> new ArrayList<>());
            Decisao decisao = decidir(transacao, new HistoricoDaConta(transacao.contaId(), anteriores));
            anteriores.add(transacao);

            int soma = decisao.score().contribuicoes().stream().mapToInt(Contribuicao::pontos).sum();
            assertThat(decisao.score().valor()).isEqualTo(soma);
            assertThat(decisao.score().faixa()).isEqualTo(MODELO_V1.faixaDe(soma));
            assertThat(decisao.score().valor() == 0)
                    .isEqualTo(decisao.avaliacao().resultado() == Resultado.SEM_ALERTA);
            faixas.add(decisao.score().faixa());
        }

        assertThat(faixas).isEqualTo(EnumSet.allOf(Faixa.class));
    }

    @Test
    void casosTemNomesEContasDistintos() {
        List<Caso> casos = CasosDeDemonstracao.todos();

        assertThat(casos).extracting(Caso::nome).doesNotHaveDuplicates();
        assertThat(casos).extracting(caso -> caso.transacao().contaId()).doesNotHaveDuplicates();
        assertThat(casos).allSatisfy(caso -> assertThat(caso.descricao()).isNotBlank());
    }

    private static Decisao decidir(Caso caso) {
        return decidir(caso.transacao(), caso.historico());
    }

    private static Decisao decidir(Transacao transacao, HistoricoDaConta historico) {
        return Decisao.tomar(MotorDeRegras.avaliar(transacao, historico, REGRAS_V1), MODELO_V1);
    }

    private static Caso caso(String nome) {
        return CasosDeDemonstracao.todos().stream().filter(c -> c.nome().equals(nome)).findFirst().orElseThrow();
    }
}
