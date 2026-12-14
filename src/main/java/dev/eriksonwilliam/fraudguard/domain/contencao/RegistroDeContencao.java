package dev.eriksonwilliam.fraudguard.domain.contencao;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.time.Instant;

/** Entrada da auditoria da contenção: quem, com que papel, por quê e quando. */
public record RegistroDeContencao(AcaoDeContencao acao, String autor, Papel papel, String justificativa, Instant em) {

    public RegistroDeContencao {
        naoNulo(acao, "ação de contenção");
        texto(autor, "autor da contenção");
        naoNulo(papel, "papel do autor da contenção");
        texto(justificativa, "justificativa da contenção");
        naoNulo(em, "instante da contenção");
    }
}
