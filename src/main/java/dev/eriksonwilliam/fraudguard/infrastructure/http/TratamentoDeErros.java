package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.application.LimiteExcedido;
import dev.eriksonwilliam.fraudguard.application.MotivoDeRecusa;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Mapeia os erros para status HTTP, sempre em ProblemDetail (RFC 9457).
 *
 * <p>Estende {@link ResponseEntityExceptionHandler} para que os erros do próprio
 * Spring (JSON malformado, rota inexistente, método errado) fiquem neste mesmo
 * advice: com dois advices, o {@code Exception} genérico daqui poderia capturar
 * esses erros antes e devolvê-los como 500. A segurança e o limite de taxa,
 * que agem antes do controller, também entregam seus erros a este advice.
 *
 * <p>401, 403 e 429 avisam a telemetria: tentativa de senha e varredura de
 * rotas só aparecem para quem opera se forem contadas.
 */
@RestControllerAdvice
class TratamentoDeErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratamentoDeErros.class);

    private final Telemetria telemetria;

    TratamentoDeErros(Telemetria telemetria) {
        this.telemetria = telemetria;
    }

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

    /** Mesma resposta para usuário inexistente e senha errada: o 401 não revela quais usuários existem. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> naoAutenticado(AuthenticationException erro) {
        telemetria.requisicaoRecusada(MotivoDeRecusa.NAO_AUTENTICADO);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"fraud-guard-demo\"")
                .body(problema(HttpStatus.UNAUTHORIZED, "Não autenticado", "credenciais ausentes ou inválidas"));
    }

    /** Rota que o papel não alcança. */
    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail rotaSemPermissao(AccessDeniedException erro) {
        telemetria.requisicaoRecusada(MotivoDeRecusa.SEM_PERMISSAO);
        return problema(HttpStatus.FORBIDDEN, "Sem permissão", "o papel do usuário não permite esta operação");
    }

    /** Regra de papel do domínio, como só ADMIN concluir caso ESCALADO. */
    @ExceptionHandler(ErroDeAutorizacao.class)
    ProblemDetail acaoSemPermissao(ErroDeAutorizacao erro) {
        telemetria.requisicaoRecusada(MotivoDeRecusa.SEM_PERMISSAO);
        return problema(HttpStatus.FORBIDDEN, "Sem permissão", erro.getMessage());
    }

    @ExceptionHandler(LimiteExcedido.class)
    ResponseEntity<ProblemDetail> limiteExcedido(LimiteExcedido erro) {
        telemetria.requisicaoRecusada(MotivoDeRecusa.LIMITE_EXCEDIDO);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(erro.segundosParaTentarDeNovo()))
                .body(problema(HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições", erro.getMessage()));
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
