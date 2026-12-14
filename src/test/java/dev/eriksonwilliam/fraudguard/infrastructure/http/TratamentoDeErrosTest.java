package dev.eriksonwilliam.fraudguard.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.application.TelemetriaGravada;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

/** O erro inesperado não passa pela API sem falha real; o mapeamento é testado direto. */
class TratamentoDeErrosTest {

    @Test
    void erroInesperadoE500GenericoSemAMensagemInterna() {
        ProblemDetail problema = new TratamentoDeErros(new TelemetriaGravada()).inesperado(new IllegalStateException("detalhe interno sensível"));

        assertThat(problema.getStatus()).isEqualTo(500);
        assertThat(problema.getTitle()).isEqualTo("Erro interno");
        assertThat(problema.getDetail()).isEqualTo("erro inesperado; consulte o log do servidor").doesNotContain("sensível");
    }
}
