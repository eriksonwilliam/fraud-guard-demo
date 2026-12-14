package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.ConsultarContencoes;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.infrastructure.http.Respostas.AvaliacaoResposta;
import dev.eriksonwilliam.fraudguard.infrastructure.http.Respostas.DecisaoResposta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Casca HTTP da avaliação: traduz a transação, chama o caso de uso, traduz a decisão. */
@RestController
@Tag(name = "Avaliação", description = "Avaliação de transações fictícias pelas regras e pelo score")
class ApiDeAvaliacoes {

    private final AvaliarTransacao avaliar;
    private final ConsultarContencoes contencoes;

    ApiDeAvaliacoes(AvaliarTransacao avaliar, ConsultarContencoes contencoes) {
        this.avaliar = avaliar;
        this.contencoes = contencoes;
    }

    @PostMapping("/avaliacoes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Avalia uma transação fictícia",
            description = "Devolve score, faixa, explicação e regras acionadas. Decisões MÉDIO e ALTO abrem caso "
                    + "na fila de revisão, e o id dele vem em casoId; BAIXO devolve casoId nulo. contaContida indica "
                    + "contenção ativa na conta, sem mudar o score.")
    @ApiResponse(responseCode = "201", description = "Transação avaliada")
    @ApiResponse(responseCode = "400", description = "Transação inválida ou corpo malformado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    AvaliacaoResposta avaliar(@RequestBody TransacaoRequisicao requisicao) {
        Decisao decisao = avaliar.executar(requisicao.paraDominio());
        // O caso já existe aqui: o encaminhamento à revisão escuta o evento de forma síncrona.
        String casoId = Caso.exigeRevisao(decisao) ? Caso.idPara(decisao) : null;
        return new AvaliacaoResposta(DecisaoResposta.de(decisao), casoId,
                contencoes.contida(decisao.avaliacao().transacao().contaId()));
    }
}
