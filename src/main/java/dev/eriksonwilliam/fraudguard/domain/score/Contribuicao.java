package dev.eriksonwilliam.fraudguard.domain.score;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

/** Quanto uma regra acionada somou ao score, e por quê. */
public record Contribuicao(String regraId, String motivo, int pontos) {

    public Contribuicao {
        texto(regraId, "id da regra da contribuição");
        texto(motivo, "motivo da contribuição da regra " + regraId);
        exigir(pontos >= 1, "contribuição da regra " + regraId + " deve ser ao menos 1 ponto");
    }
}
