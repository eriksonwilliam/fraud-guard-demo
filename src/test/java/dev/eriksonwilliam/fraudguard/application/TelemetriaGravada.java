package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Telemetria de teste: guarda cada aviso como texto curto, na ordem, para conferir o que foi avisado e o que não foi. */
public final class TelemetriaGravada implements Telemetria {

    private final List<String> avisos = Collections.synchronizedList(new ArrayList<>());

    public List<String> avisos() {
        return List.copyOf(avisos);
    }

    @Override
    public void transacaoAvaliada(Decisao decisao, Duration duracao) {
        avisos.add("avaliada " + decisao.avaliacao().transacao().id() + " em " + duracao.toSeconds() + "s");
    }

    @Override
    public void casoAberto(Caso caso) {
        avisos.add("aberto " + caso.id());
    }

    @Override
    public void casoRevisado(Caso caso) {
        avisos.add("revisado " + caso.id() + " " + caso.estado());
    }

    @Override
    public void contencaoAlterada(Contencao contencao) {
        avisos.add("contencao " + contencao.contaId() + " " + contencao.trilha().getLast().acao());
    }

    @Override
    public void requisicaoRecusada(MotivoDeRecusa motivo) {
        avisos.add("recusada " + motivo);
    }
}
