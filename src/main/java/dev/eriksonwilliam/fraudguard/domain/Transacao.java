package dev.eriksonwilliam.fraudguard.domain;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Transação fictícia de pagamento ou crédito a ser avaliada.
 *
 * @param valorEmCentavos sempre positivo; dinheiro nunca em ponto flutuante
 * @param pais código de duas letras maiúsculas (ex.: {@code BR})
 * @param ocorridaEm instante em UTC; é o único tempo que o motor usa
 */
public record Transacao(
        String id,
        String contaId,
        long valorEmCentavos,
        TipoDeTransacao tipo,
        Canal canal,
        String categoriaDoComerciante,
        String pais,
        Instant ocorridaEm) {

    private static final Pattern PAIS = Pattern.compile("[A-Z]{2}");

    public Transacao {
        texto(id, "id da transação");
        texto(contaId, "conta da transação " + id);
        exigir(valorEmCentavos > 0, "valor da transação " + id + " deve ser positivo");
        naoNulo(tipo, "tipo da transação " + id);
        naoNulo(canal, "canal da transação " + id);
        texto(categoriaDoComerciante, "categoria do comerciante da transação " + id);
        texto(pais, "país da transação " + id);
        exigir(PAIS.matcher(pais).matches(), "país da transação " + id + " deve ter duas letras maiúsculas: " + pais);
        naoNulo(ocorridaEm, "instante da transação " + id);
    }
}
