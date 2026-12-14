package dev.eriksonwilliam.fraudguard.infrastructure.observabilidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** O id de correlação: aceito quando é seguro, gerado quando não veio ou não presta, e sempre limpo no fim. */
class FiltroDeCorrelacaoTest {

    private final FiltroDeCorrelacao filtro = new FiltroDeCorrelacao(() -> "id-gerado-01");

    @Test
    void usaOIdRecebidoQuandoSeguroEOPoeNoLogDuranteARequisicao() throws Exception {
        MockHttpServletRequest requisicao = new MockHttpServletRequest("POST", "/avaliacoes");
        requisicao.addHeader(FiltroDeCorrelacao.CABECALHO, "chamador.01_A-b");
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        Map<String, String> duranteARequisicao = new HashMap<>();

        filtro.doFilter(requisicao, resposta, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest r, jakarta.servlet.ServletResponse s) {
                duranteARequisicao.putAll(MDC.getCopyOfContextMap());
            }
        });

        assertThat(resposta.getHeader(FiltroDeCorrelacao.CABECALHO)).isEqualTo("chamador.01_A-b");
        assertThat(duranteARequisicao).containsExactlyInAnyOrderEntriesOf(Map.of(
                "requestId", "chamador.01_A-b", "metodo", "POST", "caminho", "/avaliacoes"));
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }

    @Test
    void geraIdQuandoNaoVemOuNaoESeguro() throws Exception {
        for (String recebido : new String[] {null, "", "com espaço", "quebra\nde-linha", "x".repeat(65), "{\"a\":1}"}) {
            MockHttpServletRequest requisicao = new MockHttpServletRequest("GET", "/casos");
            if (recebido != null) {
                requisicao.addHeader(FiltroDeCorrelacao.CABECALHO, recebido);
            }
            MockHttpServletResponse resposta = new MockHttpServletResponse();

            filtro.doFilter(requisicao, resposta, new MockFilterChain());

            assertThat(resposta.getHeader(FiltroDeCorrelacao.CABECALHO)).as(String.valueOf(recebido)).isEqualTo("id-gerado-01");
        }
        MockHttpServletRequest noLimite = new MockHttpServletRequest("GET", "/casos");
        noLimite.addHeader(FiltroDeCorrelacao.CABECALHO, "y".repeat(64));
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(noLimite, resposta, new MockFilterChain());
        assertThat(resposta.getHeader(FiltroDeCorrelacao.CABECALHO)).isEqualTo("y".repeat(64));
    }

    @Test
    void limpaOLogMesmoQuandoARequisicaoFalha() {
        MockFilterChain falha = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest r, jakarta.servlet.ServletResponse s) {
                throw new IllegalStateException("falha no meio");
            }
        };

        assertThatThrownBy(() -> filtro.doFilter(new MockHttpServletRequest("GET", "/casos"), new MockHttpServletResponse(), falha))
                .isInstanceOf(IllegalStateException.class);
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }

    @Test
    void idAleatorioNaoSeRepeteETemFormatoDeUuid() {
        IdAleatorio ids = new IdAleatorio();

        String primeiro = ids.novo();

        assertThat(primeiro).matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
        assertThat(ids.novo()).isNotEqualTo(primeiro);
    }
}
