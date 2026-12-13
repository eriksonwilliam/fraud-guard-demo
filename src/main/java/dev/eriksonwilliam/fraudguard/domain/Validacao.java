package dev.eriksonwilliam.fraudguard.domain;

/**
 * Verificações usadas nos construtores do domínio. Lançam {@link ErroDeValidacao}
 * em vez de {@code NullPointerException}, para que todo erro de entrada tenha o
 * mesmo tipo e o mesmo mapeamento na borda.
 */
public final class Validacao {

    private Validacao() {
    }

    public static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new ErroDeValidacao(mensagem);
        }
    }

    public static <T> T naoNulo(T valor, String campo) {
        exigir(valor != null, campo + " é obrigatório");
        return valor;
    }

    public static String texto(String valor, String campo) {
        exigir(valor != null && !valor.isBlank(), campo + " é obrigatório");
        return valor;
    }
}
