package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import java.time.Duration;
import java.time.Instant;

/**
 * Caso de uso: avalia a transação contra a versão de regras em vigor e o
 * histórico da conta, calcula o score com o modelo em vigor, registra a
 * decisão, acrescenta a transação ao histórico, publica {@link TransacaoAvaliada}
 * e avisa a telemetria com quanto tempo a avaliação levou.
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
    private final Telemetria telemetria;
    private final Relogio relogio;

    public AvaliarTransacao(
            CatalogoDeRegras regras,
            CatalogoDeScore score,
            HistoricoDeTransacoes historico,
            RegistroDeDecisoes registro,
            PublicadorDeEventos publicador,
            Telemetria telemetria,
            Relogio relogio) {
        this.regras = regras;
        this.score = score;
        this.historico = historico;
        this.registro = registro;
        this.publicador = publicador;
        this.telemetria = telemetria;
        this.relogio = relogio;
    }

    public Decisao executar(Transacao transacao) {
        Validacao.naoNulo(transacao, "transação");
        Instant inicio = relogio.agora();
        Avaliacao avaliacao = MotorDeRegras.avaliar(
                transacao, historico.daConta(transacao.contaId()), regras.ativo());
        Decisao decisao = Decisao.tomar(avaliacao, score.ativo());
        registro.registrar(decisao);
        historico.registrar(transacao);
        publicador.publicar(TransacaoAvaliada.de(decisao));
        telemetria.transacaoAvaliada(decisao, Duration.between(inicio, relogio.agora()));
        return decisao;
    }
}
