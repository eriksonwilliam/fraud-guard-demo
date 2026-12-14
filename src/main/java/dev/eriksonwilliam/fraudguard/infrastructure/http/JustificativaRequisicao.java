package dev.eriksonwilliam.fraudguard.infrastructure.http;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo das ações de revisão e de contenção. Quem age vem da credencial, nunca
 * do corpo: um campo {@code revisor} aqui é campo desconhecido e dá 400.
 */
@Schema(description = "Por que a ação é tomada")
record JustificativaRequisicao(
        @Schema(description = "Obrigatória, não vazia, até " + EntradaLimitada.JUSTIFICATIVA + " caracteres",
                example = "titular fictício confirmou a compra")
                String justificativa) {

    String validada() {
        return EntradaLimitada.ate(justificativa, EntradaLimitada.JUSTIFICATIVA, "justificativa");
    }
}
