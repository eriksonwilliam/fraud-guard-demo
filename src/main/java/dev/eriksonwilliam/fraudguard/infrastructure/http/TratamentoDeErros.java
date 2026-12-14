package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Mapeia os erros para status HTTP, sempre em ProblemDetail (RFC 9457).
 *
 * <p>Estende {@link ResponseEntityExceptionHandler} para que os erros do próprio
 * Spring (JSON malformado, rota inexistente, método errado) fiquem neste mesmo
 * advice: com dois advices, o {@code Exception} genérico daqui poderia capturar
 * esses erros antes e devolvê-los como 500.
 */
@RestControllerAdvice
class TratamentoDeErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratamentoDeErros.class);

    @ExceptionHandler(ErroDeValidacao.class)
    ProblemDetail validacao(ErroDeValidacao erro) {
        return problema(HttpStatus.BAD_REQUEST, "Entrada inválida", erro.getMessage());
    }

    @ExceptionHandler(NaoEncontrado.class)
    ProblemDetail naoEncontrado(NaoEncontrado erro) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", erro.getMessage());
    }

    @ExceptionHandler(ErroDeConflito.class)
    ProblemDetail conflito(ErroDeConflito erro) {
        return problema(HttpStatus.CONFLICT, "Conflito com o estado atual", erro.getMessage());
    }

    /** Erro inesperado: vai inteiro para o log e sai genérico, sem stacktrace nem mensagem interna. */
    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception erro) {
        LOG.error("erro inesperado ao atender a requisição", erro);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "erro inesperado; consulte o log do servidor");
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
