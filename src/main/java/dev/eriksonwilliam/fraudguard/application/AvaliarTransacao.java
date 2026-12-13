package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.TransacaoAvaliada;

/**
 * Caso de uso: avalia a transação contra a versão de regras em vigor e o
 * histórico da conta, registra a decisão, acrescenta a transação ao histórico
 * e publica {@link TransacaoAvaliada}.
 *
 * <p>A avaliação acontece antes de a transação entrar no histórico, mas o
 * motor ignora a própria transação e o que for posterior a ela: avaliar de
 * novo dá o mesmo resultado.
 */
public final class AvaliarTransacao {

    private final CatalogoDeRegras catalogo;
    private final HistoricoDeTransacoes historico;
    private final RegistroDeAvaliacoes registro;
    private final PublicadorDeEventos publicador;

    public AvaliarTransacao(
            CatalogoDeRegras catalogo,
            HistoricoDeTransacoes historico,
            RegistroDeAvaliacoes registro,
            PublicadorDeEventos publicador) {
        this.catalogo = catalogo;
        this.historico = historico;
        this.registro = registro;
        this.publicador = publicador;
    }

    public Avaliacao executar(Transacao transacao) {
        Validacao.naoNulo(transacao, "transação");
        Avaliacao avaliacao = MotorDeRegras.avaliar(
                transacao, historico.daConta(transacao.contaId()), catalogo.ativo());
        registro.registrar(avaliacao);
        historico.registrar(transacao);
        publicador.publicar(TransacaoAvaliada.de(avaliacao));
        return avaliacao;
    }
}
