package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.domain.Validacao;

/**
 * Tamanho máximo dos textos que entram pela borda. Não é regra de negócio: é
 * proteção da borda contra entrada desproporcional, que iria parar na trilha
 * de auditoria e nos logs. Obrigatoriedade e formato continuam com o domínio.
 */
final class EntradaLimitada {

    static final int IDENTIFICADOR = 64;
    static final int JUSTIFICATIVA = 500;

    private EntradaLimitada() {
    }

    /** Devolve o próprio valor; nulo passa, para o domínio dizer que é obrigatório. */
    static String ate(String valor, int maximo, String campo) {
        Validacao.exigir(valor == null || valor.length() <= maximo, campo + " excede " + maximo + " caracteres");
        return valor;
    }

    static String identificador(String valor, String campo) {
        return ate(valor, IDENTIFICADOR, campo);
    }
}
