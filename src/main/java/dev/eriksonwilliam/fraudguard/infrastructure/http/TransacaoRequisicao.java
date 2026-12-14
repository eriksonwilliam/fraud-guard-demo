package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Corpo de {@code POST /avaliacoes}: uma transação fictícia. A validação é a do
 * domínio. O valor é {@code Long} e não {@code long} porque o Jackson recusa
 * primitivo ausente antes do domínio, com uma mensagem genérica; assim a
 * ausência chega ao domínio e volta com o nome do campo.
 */
@Schema(description = "Transação fictícia a avaliar")
record TransacaoRequisicao(
        @Schema(example = "tx-exemplo-01") String id,
        @Schema(example = "conta-exemplo-01") String contaId,
        @Schema(description = "Valor em centavos, sempre positivo", example = "650000") Long valorEmCentavos,
        TipoDeTransacao tipo,
        Canal canal,
        @Schema(example = "eletronicos") String categoriaDoComerciante,
        @Schema(description = "Código de duas letras maiúsculas", example = "BR") String pais,
        @Schema(description = "Instante em UTC, ISO-8601", example = "2026-03-10T14:30:00Z") Instant ocorridaEm) {

    Transacao paraDominio() {
        EntradaLimitada.identificador(id, "id da transação");
        EntradaLimitada.identificador(contaId, "conta da transação");
        EntradaLimitada.identificador(categoriaDoComerciante, "categoria do comerciante");
        Validacao.naoNulo(valorEmCentavos, "valor da transação " + id);
        return new Transacao(id, contaId, valorEmCentavos, tipo, canal, categoriaDoComerciante, pais, ocorridaEm);
    }
}
