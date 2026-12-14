package dev.eriksonwilliam.fraudguard.infrastructure.http;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo das ações de revisão. Até a fase 4 o revisor vem no corpo; com
 * autenticação, passa a vir da credencial.
 */
@Schema(description = "Quem revisa e por quê")
record RevisaoRequisicao(
        @Schema(example = "revisor-demo-01") String revisor,
        @Schema(description = "Obrigatória, não pode ser vazia", example = "titular fictício confirmou a compra")
                String justificativa) {}
