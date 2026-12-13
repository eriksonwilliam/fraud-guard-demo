package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;

/**
 * Caso de uso: avalia a transação contra a versão de regras em vigor e o
 * histórico da conta, calcula o score com o modelo em vigor, registra a
 * decisão, acrescenta a transação ao histórico e publica {@link TransacaoAvaliada}.
 *
 * <p>A avaliação acontece antes de a transação entrar no histórico, mas o
 * motor ignora a própria transação e o que for posterior a ela: avaliar de
 * novo dá a mesma decisão.
 */
public final class AvaliarTransacao {

    private final CatalogoDeRegras regras;
    private final CatalogoDeScore score;
    private final HistoricoDeTransacoes historico;
    private final RegistroDeDecisoes registro;
    private final PublicadorDeEventos publicador;

    public AvaliarTransacao(
            CatalogoDeRegras regras,
            CatalogoDeScore score,
            HistoricoDeTransacoes historico,
            RegistroDeDecisoes registro,
            PublicadorDeEventos publicador) {
        this.regras = regras;
        this.score = score;
        this.historico = historico;
        this.registro = registro;
        this.publicador = publicador;
    }

    public Decisao executar(Transacao transacao) {
        Validacao.naoNulo(transacao, "transação");
        Avaliacao avaliacao = MotorDeRegras.avaliar(
                transacao, historico.daConta(transacao.contaId()), regras.ativo());
        Decisao decisao = Decisao.tomar(avaliacao, score.ativo());
        registro.registrar(decisao);
        historico.registrar(transacao);
        publicador.publicar(TransacaoAvaliada.de(decisao));
        return decisao;
    }
}
