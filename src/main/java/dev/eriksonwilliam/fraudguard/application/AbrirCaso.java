package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.NaoEncontrado;
import dev.eriksonwilliam.fraudguard.domain.Validacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.List;
import java.util.Optional;

/**
 * Caso de uso: encaminha para revisão humana a decisão mais recente da
 * transação, se ela for de risco MÉDIO ou ALTO.
 *
 * <p>Idempotente: se a transação já tem caso, devolve o existente sem mudar
 * nada, mesmo que uma reavaliação tenha produzido outra decisão. O caso
 * revisa a decisão que o abriu.
 */
public final class AbrirCaso {

    private final RegistroDeDecisoes decisoes;
    private final RepositorioDeCasos casos;
    private final Relogio relogio;

    public AbrirCaso(RegistroDeDecisoes decisoes, RepositorioDeCasos casos, Relogio relogio) {
        this.decisoes = decisoes;
        this.casos = casos;
        this.relogio = relogio;
    }

    /** Vazio quando a decisão não exige revisão. */
    public Optional<Caso> executar(String transacaoId) {
        Validacao.texto(transacaoId, "transação");
        List<Decisao> daTransacao = decisoes.daTransacao(transacaoId);
        if (daTransacao.isEmpty()) {
            throw new NaoEncontrado("nenhuma decisão para a transação " + transacaoId);
        }
        Decisao decisao = daTransacao.getLast();
        if (!Caso.exigeRevisao(decisao)) {
            return Optional.empty();
        }
        Optional<Caso> existente = casos.porId(Caso.idPara(decisao));
        if (existente.isPresent()) {
            return existente;
        }
        Caso caso = Caso.abrir(decisao, relogio.agora());
        casos.salvar(caso);
        return Optional.of(caso);
    }
}
