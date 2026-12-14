package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.application.ConsultarContencoes;
import dev.eriksonwilliam.fraudguard.application.ConterConta;
import dev.eriksonwilliam.fraudguard.infrastructure.http.Respostas.ContencaoResposta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Casca HTTP da contenção simulada de contas fictícias. Só ADMIN. */
@RestController
@Tag(name = "Contenção", description = "Bloqueio simulado e reversível de contas fictícias, com auditoria")
class ApiDeContencao {

    /** Respostas de erro comuns a aplicar e reverter. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "400", description = "Justificativa vazia ou longa demais, ou corpo malformado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Só ADMIN aplica ou reverte contenção",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "A conta já está contida, não está contida, ou outra ação gravou antes",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @interface RespostasDaContencao {}

    private final ConterConta conter;
    private final ConsultarContencoes consulta;

    ApiDeContencao(ConterConta conter, ConsultarContencoes consulta) {
        this.conter = conter;
        this.consulta = consulta;
    }

    @PostMapping("/contas/{contaId}/contencao")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aplica contenção na conta",
            description = "Bloqueio simulado: as próximas avaliações da conta saem com contaContida, sem mudar o score.")
    @ApiResponse(responseCode = "201", description = "Contenção aplicada e auditada")
    @RespostasDaContencao
    ContencaoResposta aplicar(@PathVariable String contaId, @RequestBody JustificativaRequisicao requisicao,
            Authentication quem) {
        return ContencaoResposta.de(conter.aplicar(
                EntradaLimitada.identificador(contaId, "conta"), UsuarioAutenticado.de(quem), requisicao.validada()));
    }

    @PostMapping("/contas/{contaId}/contencao/reversao")
    @Operation(summary = "Reverte a contenção da conta")
    @ApiResponse(responseCode = "200", description = "Contenção revertida e auditada")
    @ApiResponse(responseCode = "404", description = "A conta nunca foi contida",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @RespostasDaContencao
    ContencaoResposta reverter(@PathVariable String contaId, @RequestBody JustificativaRequisicao requisicao,
            Authentication quem) {
        return ContencaoResposta.de(conter.reverter(
                EntradaLimitada.identificador(contaId, "conta"), UsuarioAutenticado.de(quem), requisicao.validada()));
    }

    @GetMapping("/contencoes")
    @Operation(summary = "Auditoria da contenção",
            description = "Todas as contenções, ativas e revertidas, com quem, papel, justificativa e instante de cada ação.")
    List<ContencaoResposta> auditoria() {
        return consulta.todas().stream().map(ContencaoResposta::de).toList();
    }
}
