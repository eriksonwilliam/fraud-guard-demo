package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.Dinheiro;
import dev.eriksonwilliam.fraudguard.domain.HistoricoDaConta;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import java.util.Optional;

/** Aciona quando o valor é estritamente maior que o limite; igual ao limite não aciona. */
public record ValorAcimaDoLimite(String id, boolean ativa, long limiteEmCentavos) implements Regra {

    public ValorAcimaDoLimite {
        texto(id, "id da regra");
        exigir(limiteEmCentavos > 0, "regra " + id + ": limiteEmCentavos deve ser positivo");
    }

    @Override
    public Optional<RegraAcionada> avaliar(Transacao transacao, HistoricoDaConta historico) {
        if (transacao.valorEmCentavos() <= limiteEmCentavos) {
            return Optional.empty();
        }
        return Optional.of(new RegraAcionada(id, "Valor acima do limite",
                Dinheiro.formatar(transacao.valorEmCentavos()) + " > limite de " + Dinheiro.formatar(limiteEmCentavos)));
    }
}
