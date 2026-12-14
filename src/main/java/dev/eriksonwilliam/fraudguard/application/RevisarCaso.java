package dev.eriksonwilliam.fraudguard.application;

import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;

/**
 * Caso de uso: o revisor aprova, recusa ou escala um caso, sempre com
 * justificativa. As regras de transição e a trilha ficam em {@link Caso}; aqui
 * só se busca o caso, se carimba o instante pelo relógio (nunca pelo chamador)
 * e se guarda o resultado.
 */
public final class RevisarCaso {

    private final ConsultarCasos consulta;
    private final RepositorioDeCasos casos;
    private final Relogio relogio;

    public RevisarCaso(ConsultarCasos consulta, RepositorioDeCasos casos, Relogio relogio) {
        this.consulta = consulta;
        this.casos = casos;
        this.relogio = relogio;
    }

    public Caso aprovar(String casoId, String revisor, String justificativa) {
        return guardar(consulta.detalhe(casoId).aprovar(revisor, justificativa, relogio.agora()));
    }

    public Caso recusar(String casoId, String revisor, String justificativa) {
        return guardar(consulta.detalhe(casoId).recusar(revisor, justificativa, relogio.agora()));
    }

    public Caso escalar(String casoId, String revisor, String justificativa) {
        return guardar(consulta.detalhe(casoId).escalar(revisor, justificativa, relogio.agora()));
    }

    private Caso guardar(Caso revisado) {
        casos.salvar(revisado);
        return revisado;
    }
}
