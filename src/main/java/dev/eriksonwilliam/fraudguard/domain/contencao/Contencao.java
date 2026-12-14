package dev.eriksonwilliam.fraudguard.domain.contencao;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Contenção simulada de uma conta fictícia: bloqueio que pode ser aplicado e
 * revertido, sem efeito fora da demonstração. Uma por conta, imutável, com a
 * trilha de auditoria que só cresce. Aplicar de novo depois de reverter
 * continua a mesma trilha.
 *
 * <p>Só ADMIN aplica ou reverte (ADR-005).
 */
public record Contencao(String contaId, List<RegistroDeContencao> trilha) {

    public Contencao {
        texto(contaId, "conta da contenção");
        naoNulo(trilha, "trilha da contenção da conta " + contaId);
        exigir(!trilha.isEmpty() && trilha.getFirst().acao() == AcaoDeContencao.APLICAR,
                "a trilha da contenção da conta " + contaId + " deve começar por uma aplicação");
        trilha = List.copyOf(trilha);
    }

    /** Primeira contenção da conta. */
    public static Contencao aplicarEm(String contaId, Usuario quem, String justificativa, Instant em) {
        exigirAdmin(quem, contaId);
        return new Contencao(contaId, List.of(new RegistroDeContencao(
                AcaoDeContencao.APLICAR, quem.nome(), quem.papel(), justificativa, em)));
    }

    public boolean ativa() {
        return trilha.getLast().acao() == AcaoDeContencao.APLICAR;
    }

    /** Tamanho da trilha: como a trilha só cresce, identifica a versão guardada. */
    public int versao() {
        return trilha.size();
    }

    /** Aplica de novo uma contenção já revertida. */
    public Contencao aplicar(Usuario quem, String justificativa, Instant em) {
        return agir(AcaoDeContencao.APLICAR, quem, justificativa, em);
    }

    public Contencao reverter(Usuario quem, String justificativa, Instant em) {
        return agir(AcaoDeContencao.REVERTER, quem, justificativa, em);
    }

    private Contencao agir(AcaoDeContencao acao, Usuario quem, String justificativa, Instant em) {
        exigirAdmin(quem, contaId);
        naoNulo(em, "instante da contenção");
        if (ativa() == (acao == AcaoDeContencao.APLICAR)) {
            throw new ErroDeConflito("conta " + contaId + (ativa() ? " já está contida" : " não está contida"));
        }
        exigir(!em.isBefore(trilha.getLast().em()),
                "instante da contenção da conta " + contaId + " é anterior ao último registro da trilha");
        List<RegistroDeContencao> novaTrilha = new ArrayList<>(trilha);
        novaTrilha.add(new RegistroDeContencao(acao, quem.nome(), quem.papel(), justificativa, em));
        return new Contencao(contaId, novaTrilha);
    }

    private static void exigirAdmin(Usuario quem, String contaId) {
        naoNulo(quem, "autor da contenção da conta " + contaId);
        if (quem.papel() != Papel.ADMIN) {
            throw new ErroDeAutorizacao("papel " + quem.papel() + " não aplica nem reverte contenção");
        }
    }
}
