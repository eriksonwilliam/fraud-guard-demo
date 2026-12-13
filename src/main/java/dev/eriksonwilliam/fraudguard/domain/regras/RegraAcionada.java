package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

/**
 * Motivo registrado de uma decisão.
 *
 * @param motivo o que a regra afirma, em linguagem de negócio
 * @param evidencia os valores que levaram à afirmação, para o revisor conferir
 */
public record RegraAcionada(String regraId, String motivo, String evidencia) {

    public RegraAcionada {
        texto(regraId, "id da regra acionada");
        texto(motivo, "motivo da regra " + regraId);
        texto(evidencia, "evidência da regra " + regraId);
    }
}
