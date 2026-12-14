package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import java.util.function.UnaryOperator;

/**
 * Caso de uso: o revisor aprova, recusa ou escala um caso, sempre com
 * justificativa. As regras de transição e a trilha ficam em {@link Caso}; aqui
 * só se busca o caso, se carimba o instante pelo relógio (nunca pelo chamador)
 * e se guarda o resultado.
 *
 * <p>A gravação só acontece se o caso ainda for a versão lida. Se outra
 * revisão gravou no meio, esta falha com {@link ErroDeConflito}, sem
 * nova tentativa: o revisor decidiu olhando um estado que não existe mais.
 * Duas revisões simultâneas do mesmo caso produzem exatamente uma transição.
 */
public final class RevisarCaso {

    private final ConsultarCasos consulta;
    private final RepositorioDeCasos casos;
    private final Relogio relogio;
    private final Telemetria telemetria;

    public RevisarCaso(ConsultarCasos consulta, RepositorioDeCasos casos, Relogio relogio, Telemetria telemetria) {
        this.consulta = consulta;
        this.casos = casos;
        this.relogio = relogio;
        this.telemetria = telemetria;
    }

    public Caso aprovar(String casoId, Usuario revisor, String justificativa) {
        return revisar(casoId, caso -> caso.aprovar(revisor, justificativa, relogio.agora()));
    }

    public Caso recusar(String casoId, Usuario revisor, String justificativa) {
        return revisar(casoId, caso -> caso.recusar(revisor, justificativa, relogio.agora()));
    }

    public Caso escalar(String casoId, Usuario revisor, String justificativa) {
        return revisar(casoId, caso -> caso.escalar(revisor, justificativa, relogio.agora()));
    }

    private Caso revisar(String casoId, UnaryOperator<Caso> acao) {
        Caso lido = consulta.detalhe(casoId);
        Caso revisado = acao.apply(lido);
        if (!casos.substituir(lido, revisado)) {
            throw new ErroDeConflito("caso " + casoId + " foi alterado por outra revisão enquanto esta era decidida");
        }
        telemetria.casoRevisado(revisado);
        return revisado;
    }
}
