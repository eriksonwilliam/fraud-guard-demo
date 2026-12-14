package dev.eriksonwilliam.fraudguard.infrastructure.observabilidade;

import dev.eriksonwilliam.fraudguard.application.GeradorDeId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Dá a cada requisição um id de correlação (ADR-006): todo log dela leva o id,
 * e a resposta o devolve no cabeçalho {@value #CABECALHO}, inclusive nos erros.
 * Quem chama pode mandar o próprio id para costurar com o log do lado de lá.
 *
 * <p>O id recebido só é aceito se for curto e de caracteres seguros. Do
 * contrário, gera-se outro: o valor vai para o log, e um cliente não pode
 * injetar quebra de linha nem campo falso por ali.
 *
 * <p>Roda antes de todos os outros filtros, inclusive a segurança, para que o
 * 401 e o 429 também saiam correlacionados.
 */
public final class FiltroDeCorrelacao extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Request-Id";
    static final String CHAVE_ID = "requestId";
    static final String CHAVE_METODO = "metodo";
    static final String CHAVE_CAMINHO = "caminho";

    private static final Pattern ID_ACEITO = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private final GeradorDeId ids;

    public FiltroDeCorrelacao(GeradorDeId ids) {
        this.ids = ids;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String recebido = requisicao.getHeader(CABECALHO);
        String id = recebido != null && ID_ACEITO.matcher(recebido).matches() ? recebido : ids.novo();
        resposta.setHeader(CABECALHO, id);
        MDC.put(CHAVE_ID, id);
        MDC.put(CHAVE_METODO, requisicao.getMethod());
        MDC.put(CHAVE_CAMINHO, requisicao.getRequestURI());
        try {
            cadeia.doFilter(requisicao, resposta);
        } finally {
            MDC.remove(CHAVE_ID);
            MDC.remove(CHAVE_METODO);
            MDC.remove(CHAVE_CAMINHO);
        }
    }
}
