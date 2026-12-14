package dev.eriksonwilliam.fraudguard.infrastructure.seguranca;

import dev.eriksonwilliam.fraudguard.application.LimitarTaxa;
import dev.eriksonwilliam.fraudguard.application.LimiteExcedido;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Aplica o limite de taxa por IP antes da autenticação, para frear também a
 * tentativa de senha por força bruta. O health do actuator fica de fora: o
 * orquestrador não pode ser barrado.
 *
 * <p>Usa o IP da conexão ({@code getRemoteAddr}) e ignora
 * {@code X-Forwarded-For}: sem proxy confiável na frente, esse cabeçalho é
 * escolhido pelo próprio cliente. A resposta 429 sai pelo mesmo tratamento de
 * erros da API, em ProblemDetail.
 */
final class FiltroDeLimiteDeTaxa extends OncePerRequestFilter {

    private final LimitarTaxa limitar;
    private final HandlerExceptionResolver erros;

    FiltroDeLimiteDeTaxa(LimitarTaxa limitar, HandlerExceptionResolver erros) {
        this.limitar = limitar;
        this.erros = erros;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        return requisicao.getRequestURI().startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        try {
            limitar.registrar(requisicao.getRemoteAddr());
        } catch (LimiteExcedido excedido) {
            erros.resolveException(requisicao, resposta, null, excedido);
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
