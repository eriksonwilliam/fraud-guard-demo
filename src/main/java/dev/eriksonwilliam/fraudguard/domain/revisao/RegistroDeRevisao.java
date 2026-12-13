package dev.eriksonwilliam.fraudguard.domain.revisao;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import java.time.Instant;

/**
 * Uma entrada da trilha de auditoria do caso: quem fez o quê, quando, por quê
 * e em que estado o caso ficou. O estado anterior é o da entrada anterior.
 *
 * @param autor id fictício do revisor, ou {@value Caso#SISTEMA} na abertura
 */
public record RegistroDeRevisao(
        AcaoDeRevisao acao, String autor, String justificativa, Instant em, EstadoDoCaso estadoResultante) {

    public RegistroDeRevisao {
        naoNulo(acao, "ação da revisão");
        texto(autor, "autor da ação " + acao);
        texto(justificativa, "justificativa da ação " + acao);
        naoNulo(em, "instante da ação " + acao);
        naoNulo(estadoResultante, "estado resultante da ação " + acao);
    }
}
