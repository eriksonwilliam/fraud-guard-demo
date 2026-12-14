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
 * nada, mesmo que uma reavaliação tenha produzido outra decisão e mesmo que o
 * caso já esteja APROVADO ou RECUSADO. O caso revisa a decisão que o abriu e
 * nunca é reaberto. A abertura é atômica no repositório: duas aberturas
 * simultâneas da mesma transação guardam um caso só e devolvem esse mesmo caso.
 */
public final class AbrirCaso {

    private final RegistroDeDecisoes decisoes;
    private final RepositorioDeCasos casos;
    private final Relogio relogio;
    private final Telemetria telemetria;

    public AbrirCaso(RegistroDeDecisoes decisoes, RepositorioDeCasos casos, Relogio relogio, Telemetria telemetria) {
        this.decisoes = decisoes;
        this.casos = casos;
        this.relogio = relogio;
        this.telemetria = telemetria;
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
        Caso novo = Caso.abrir(decisao, relogio.agora());
        Caso guardado = casos.abrirSeAusente(novo);
        // Mesma instância: foi esta chamada que abriu. Reabrir um caso existente não é evento.
        if (guardado == novo) {
            telemetria.casoAberto(guardado);
        }
        return Optional.of(guardado);
    }
}
