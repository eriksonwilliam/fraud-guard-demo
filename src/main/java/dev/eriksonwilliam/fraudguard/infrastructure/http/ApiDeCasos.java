package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.application.ConsultarCasos;
import dev.eriksonwilliam.fraudguard.application.RevisarCaso;
import dev.eriksonwilliam.fraudguard.infrastructure.http.Respostas.CasoDetalhe;
import dev.eriksonwilliam.fraudguard.infrastructure.http.Respostas.CasoResumo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Casca HTTP da fila de revisão humana: consulta e as três ações do revisor.
 * Quem revisa vem da credencial autenticada.
 */
@RestController
@RequestMapping("/casos")
@Tag(name = "Revisão humana", description = "Fila de casos MÉDIO e ALTO e as ações do revisor")
class ApiDeCasos {

    /** Respostas de erro comuns às três ações de revisão. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "200", description = "Ação registrada na trilha")
    @ApiResponse(responseCode = "400", description = "Justificativa vazia ou longa demais, ou corpo malformado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Papel sem permissão: só REVISOR e ADMIN revisam, e só ADMIN conclui caso ESCALADO",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Caso inexistente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "O estado do caso não aceita a ação, ou outra revisão gravou antes",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @interface RespostasDaRevisao {}

    private final ConsultarCasos consulta;
    private final RevisarCaso revisar;

    ApiDeCasos(ConsultarCasos consulta, RevisarCaso revisar) {
        this.consulta = consulta;
        this.revisar = revisar;
    }

    @GetMapping
    @Operation(summary = "Fila de revisão",
            description = "Casos PENDENTE e ESCALADO: escalados primeiro, depois maior score, depois o mais antigo.")
    List<CasoResumo> fila() {
        return consulta.fila().stream().map(CasoResumo::de).toList();
    }

    @GetMapping("/{casoId}")
    @Operation(summary = "Detalhe do caso", description = "Decisão que abriu o caso e a trilha completa, inclusive de casos concluídos.")
    @ApiResponse(responseCode = "200", description = "Caso encontrado")
    @ApiResponse(responseCode = "404", description = "Caso inexistente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    CasoDetalhe detalhe(@PathVariable String casoId) {
        return CasoDetalhe.de(consulta.detalhe(EntradaLimitada.identificador(casoId, "caso")));
    }

    @PostMapping("/{casoId}/aprovacao")
    @Operation(summary = "Aprova o caso", description = "PENDENTE ou ESCALADO para APROVADO. ESCALADO só por ADMIN.")
    @RespostasDaRevisao
    CasoDetalhe aprovar(@PathVariable String casoId, @RequestBody JustificativaRequisicao requisicao, Authentication quem) {
        return CasoDetalhe.de(revisar.aprovar(
                EntradaLimitada.identificador(casoId, "caso"), UsuarioAutenticado.de(quem), requisicao.validada()));
    }

    @PostMapping("/{casoId}/recusa")
    @Operation(summary = "Recusa o caso", description = "PENDENTE ou ESCALADO para RECUSADO. ESCALADO só por ADMIN.")
    @RespostasDaRevisao
    CasoDetalhe recusar(@PathVariable String casoId, @RequestBody JustificativaRequisicao requisicao, Authentication quem) {
        return CasoDetalhe.de(revisar.recusar(
                EntradaLimitada.identificador(casoId, "caso"), UsuarioAutenticado.de(quem), requisicao.validada()));
    }

    @PostMapping("/{casoId}/escalada")
    @Operation(summary = "Escala o caso", description = "PENDENTE para ESCALADO; o caso vai para o topo da fila.")
    @RespostasDaRevisao
    CasoDetalhe escalar(@PathVariable String casoId, @RequestBody JustificativaRequisicao requisicao, Authentication quem) {
        return CasoDetalhe.de(revisar.escalar(
                EntradaLimitada.identificador(casoId, "caso"), UsuarioAutenticado.de(quem), requisicao.validada()));
    }
}
