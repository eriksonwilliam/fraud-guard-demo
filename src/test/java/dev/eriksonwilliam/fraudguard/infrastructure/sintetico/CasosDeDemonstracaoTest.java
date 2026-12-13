package dev.eriksonwilliam.fraudguard.infrastructure.sintetico;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.Regra;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.infrastructure.regras.LeitorDeConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao.Caso;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Resultado esperado de cada caso de demonstração contra a versão 1 das regras.
 * É a mesma tabela do README: se uma mudança no motor alterar um desfecho,
 * este teste quebra antes de a documentação ficar errada.
 */
class CasosDeDemonstracaoTest {

    private static final ConjuntoDeRegras V1 = new LeitorDeConjuntoDeRegras("regras").ler(1);

    private static final Map<String, List<String>> ESPERADO = new LinkedHashMap<>();

    static {
        ESPERADO.put("compra-comum", List.of());
        ESPERADO.put("valor-alto", List.of("R01-valor-acima-do-limite"));
        ESPERADO.put("rajada", List.of("R02-velocidade"));
        ESPERADO.put("madrugada", List.of("R03-horario-atipico"));
        ESPERADO.put("pais-novo", List.of("R04-pais-fora-do-habitual"));
        ESPERADO.put("categoria-de-risco", List.of("R05-categoria-de-risco"));
        ESPERADO.put("varios-motivos", List.of("R01-valor-acima-do-limite", "R03-horario-atipico",
                "R04-pais-fora-do-habitual", "R05-categoria-de-risco"));
        ESPERADO.put("primeira-transacao-no-exterior", List.of());
    }

    @Test
    void cadaCasoAcionaExatamenteAsRegrasEsperadas() {
        Map<String, List<String>> obtido = new LinkedHashMap<>();
        for (Caso caso : CasosDeDemonstracao.todos()) {
            Avaliacao avaliacao = MotorDeRegras.avaliar(caso.transacao(), caso.historico(), V1);
            obtido.put(caso.nome(), avaliacao.acionadas().stream().map(RegraAcionada::regraId).toList());
        }

        assertThat(obtido).containsExactlyEntriesOf(ESPERADO);
    }

    @Test
    void todaRegraDaVersaoUmApareceEmAlgumCaso() {
        Set<String> demonstradas = ESPERADO.values().stream().flatMap(List::stream).collect(Collectors.toSet());

        assertThat(demonstradas).containsExactlyInAnyOrderElementsOf(V1.regras().stream().map(Regra::id).toList());
    }

    @Test
    void evidenciasDoCasoComVariosMotivos() {
        Caso caso = CasosDeDemonstracao.todos().stream()
                .filter(c -> c.nome().equals("varios-motivos"))
                .findFirst()
                .orElseThrow();

        assertThat(MotorDeRegras.avaliar(caso.transacao(), caso.historico(), V1).acionadas())
                .extracting(RegraAcionada::evidencia)
                .containsExactly(
                        "R$ 9.900,00 > limite de R$ 5.000,00",
                        "05h UTC, dentro da faixa 04h–08h UTC",
                        "PT; habituais: BR",
                        "categoria joias está na lista de risco");
    }

    @Test
    void casosTemNomesEContasDistintos() {
        List<Caso> casos = CasosDeDemonstracao.todos();

        assertThat(casos).extracting(Caso::nome).doesNotHaveDuplicates();
        assertThat(casos).extracting(caso -> caso.transacao().contaId()).doesNotHaveDuplicates();
        assertThat(casos).allSatisfy(caso -> assertThat(caso.descricao()).isNotBlank());
    }
}
