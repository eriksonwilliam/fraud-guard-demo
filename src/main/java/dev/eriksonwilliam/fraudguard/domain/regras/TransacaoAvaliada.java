package dev.eriksonwilliam.fraudguard.domain.regras;

import java.util.List;

/**
 * Evento de domínio publicado a cada avaliação. Carrega só identificadores e o
 * desfecho, não a transação inteira: quem precisar do detalhe consulta o
 * registro de avaliações.
 */
public record TransacaoAvaliada(
        String transacaoId, String contaId, int versaoDasRegras, Resultado resultado, List<String> regrasAcionadas) {

    public TransacaoAvaliada {
        regrasAcionadas = List.copyOf(regrasAcionadas);
    }

    public static TransacaoAvaliada de(Avaliacao avaliacao) {
        return new TransacaoAvaliada(
                avaliacao.transacao().id(),
                avaliacao.transacao().contaId(),
                avaliacao.versaoDasRegras(),
                avaliacao.resultado(),
                avaliacao.acionadas().stream().map(RegraAcionada::regraId).toList());
    }
}
