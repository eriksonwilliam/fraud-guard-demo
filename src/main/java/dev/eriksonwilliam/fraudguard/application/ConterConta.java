package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import java.util.Optional;

/**
 * Caso de uso: aplica e reverte a contenção simulada de uma conta fictícia.
 * As regras (só ADMIN, justificativa obrigatória, sem aplicar duas vezes) ficam
 * em {@link Contencao}. Aqui se carimba o instante pelo relógio e se grava de
 * forma atômica: quem perde uma corrida recebe {@link ErroDeConflito}, como na
 * revisão (ADR-003).
 */
public final class ConterConta {

    private final RepositorioDeContencoes contencoes;
    private final Relogio relogio;
    private final Telemetria telemetria;

    public ConterConta(RepositorioDeContencoes contencoes, Relogio relogio, Telemetria telemetria) {
        this.contencoes = contencoes;
        this.relogio = relogio;
        this.telemetria = telemetria;
    }

    public Contencao aplicar(String contaId, Usuario quem, String justificativa) {
        Validacao.texto(contaId, "conta");
        Optional<Contencao> lida = contencoes.daConta(contaId);
        if (lida.isEmpty()) {
            Contencao nova = Contencao.aplicarEm(contaId, quem, justificativa, relogio.agora());
            if (!contencoes.criarSeAusente(nova)) {
                throw alteradaNoMeio(contaId);
            }
            telemetria.contencaoAlterada(nova);
            return nova;
        }
        return substituir(lida.get(), lida.get().aplicar(quem, justificativa, relogio.agora()));
    }

    public Contencao reverter(String contaId, Usuario quem, String justificativa) {
        Validacao.texto(contaId, "conta");
        Contencao lida = contencoes.daConta(contaId)
                .orElseThrow(() -> new NaoEncontrado("conta " + contaId + " nunca foi contida"));
        return substituir(lida, lida.reverter(quem, justificativa, relogio.agora()));
    }

    private Contencao substituir(Contencao lida, Contencao nova) {
        if (!contencoes.substituir(lida, nova)) {
            throw alteradaNoMeio(lida.contaId());
        }
        telemetria.contencaoAlterada(nova);
        return nova;
    }

    private static ErroDeConflito alteradaNoMeio(String contaId) {
        return new ErroDeConflito("contenção da conta " + contaId + " foi alterada por outra ação enquanto esta era decidida");
    }
}
