package dev.eriksonwilliam.fraudguard.domain.decisao;

import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.regras.Resultado;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import java.util.List;

/**
 * Evento de domínio publicado a cada decisão. Carrega identificadores, versões
 * e o desfecho, não a transação inteira: quem precisar do detalhe consulta o
 * registro de decisões.
 */
public record TransacaoAvaliada(
        String transacaoId,
        String contaId,
        int versaoDasRegras,
        int versaoDoModeloDeScore,
        Resultado resultado,
        int score,
        Faixa faixa,
        List<String> regrasAcionadas) {

    public TransacaoAvaliada {
        regrasAcionadas = List.copyOf(regrasAcionadas);
    }

    public static TransacaoAvaliada de(Decisao decisao) {
        var avaliacao = decisao.avaliacao();
        return new TransacaoAvaliada(
                avaliacao.transacao().id(),
                avaliacao.transacao().contaId(),
                avaliacao.versaoDasRegras(),
                decisao.versaoDoModeloDeScore(),
                avaliacao.resultado(),
                decisao.score().valor(),
                decisao.score().faixa(),
                avaliacao.acionadas().stream().map(RegraAcionada::regraId).toList());
    }
}
