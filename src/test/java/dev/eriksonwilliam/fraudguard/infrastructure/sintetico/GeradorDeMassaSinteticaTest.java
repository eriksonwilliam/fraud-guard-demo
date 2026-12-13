package dev.eriksonwilliam.fraudguard.infrastructure.sintetico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GeradorDeMassaSinteticaTest {

    private static final Instant INICIO = Instant.parse("2026-12-01T00:00:00Z");

    @Test
    void mesmaSementeGeraAMesmaMassa() {
        assertThat(new GeradorDeMassaSintetica(7).gerar(500, 20, INICIO))
                .isEqualTo(new GeradorDeMassaSintetica(7).gerar(500, 20, INICIO));
    }

    @Test
    void sementesDiferentesGeramMassasDiferentes() {
        assertThat(new GeradorDeMassaSintetica(7).gerar(50, 20, INICIO))
                .isNotEqualTo(new GeradorDeMassaSintetica(8).gerar(50, 20, INICIO));
    }

    @Test
    void massaRespeitaOsLimitesDeclarados() {
        List<Transacao> massa = new GeradorDeMassaSintetica(1).gerar(1_000, 20, INICIO);

        assertThat(massa).hasSize(1_000);
        assertThat(massa.getFirst().id()).isEqualTo("tx-000001");
        for (int i = 1; i < massa.size(); i++) {
            assertThat(massa.get(i).ocorridaEm()).isAfter(massa.get(i - 1).ocorridaEm());
        }
        assertThat(massa).allSatisfy(transacao -> {
            assertThat(transacao.contaId()).matches("conta-00(0[1-9]|1\\d|20)");
            assertThat(transacao.valorEmCentavos()).isBetween(1_000L, 600_999L);
            assertThat(GeradorDeMassaSintetica.CATEGORIAS).contains(transacao.categoriaDoComerciante());
        });
    }

    @Test
    void massaTemTransacoesNoBrasilENoExterior() {
        Set<String> paises = new GeradorDeMassaSintetica(1).gerar(1_000, 20, INICIO).stream()
                .map(Transacao::pais)
                .collect(Collectors.toSet());

        assertThat(paises).contains("BR").containsAnyElementsOf(GeradorDeMassaSintetica.PAISES_NO_EXTERIOR);
    }

    @Test
    void parametrosInvalidos() {
        GeradorDeMassaSintetica gerador = new GeradorDeMassaSintetica(1);

        assertThatThrownBy(() -> gerador.gerar(0, 1, INICIO))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("quantidade deve ser ao menos 1");
        assertThatThrownBy(() -> gerador.gerar(1, 0, INICIO))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("contas deve ser ao menos 1");
        assertThatThrownBy(() -> gerador.gerar(1, 1, null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("início da massa é obrigatório");
    }
}
