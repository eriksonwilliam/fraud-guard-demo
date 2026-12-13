package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;

import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.List;

/**
 * Decisão sobre uma transação: a versão das regras usada e as regras que
 * acionaram, em ordem de id. O resultado deriva das regras acionadas; não há
 * como ter alerta sem motivo nem motivo sem alerta.
 */
public record Avaliacao(Transacao transacao, int versaoDasRegras, List<RegraAcionada> acionadas) {

    public Avaliacao {
        naoNulo(transacao, "transação avaliada");
        exigir(versaoDasRegras >= 1, "versão das regras da avaliação deve ser ao menos 1");
        acionadas = List.copyOf(naoNulo(acionadas, "regras acionadas"));
    }

    public Resultado resultado() {
        return acionadas.isEmpty() ? Resultado.SEM_ALERTA : Resultado.COM_ALERTA;
    }
}
