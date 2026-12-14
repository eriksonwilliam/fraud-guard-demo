package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import java.util.List;

/** Casos de uso de leitura da contenção: a auditoria completa e se uma conta está contida agora. */
public final class ConsultarContencoes {

    private final RepositorioDeContencoes contencoes;

    public ConsultarContencoes(RepositorioDeContencoes contencoes) {
        this.contencoes = contencoes;
    }

    /** Todas as contenções, ativas e revertidas, com a trilha completa. */
    public List<Contencao> todas() {
        return contencoes.todas();
    }

    public boolean contida(String contaId) {
        return contencoes.daConta(contaId).map(Contencao::ativa).orElse(false);
    }
}
