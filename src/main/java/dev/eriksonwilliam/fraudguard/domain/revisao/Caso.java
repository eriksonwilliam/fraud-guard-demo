package dev.eriksonwilliam.fraudguard.domain.revisao;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.ErroDeAutorizacao;
import dev.eriksonwilliam.fraudguard.domain.ErroDeConflito;
import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.Usuario;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Caso de revisão humana de uma decisão de risco MÉDIO ou ALTO. Imutável: cada
 * ação devolve um novo caso com uma entrada a mais na trilha, que só cresce.
 * O estado atual é o da última entrada.
 *
 * <p>O caso guarda a decisão inteira (score, explicação, regras acionadas e
 * evidências), do jeito que ela era quando o caso foi aberto.
 *
 * <p>Só revisor e admin agem sobre um caso, e só admin conclui um caso
 * ESCALADO: escalar é pedir uma segunda opinião acima do revisor (ADR-005).
 */
public record Caso(String id, Decisao decisao, List<RegistroDeRevisao> trilha) {

    /** Autor da entrada de abertura. */
    public static final String SISTEMA = "sistema";

    /** Faixas que exigem revisão humana. */
    public static final Set<Faixa> FAIXAS_EM_REVISAO = Set.of(Faixa.MEDIO, Faixa.ALTO);

    public Caso {
        naoNulo(decisao, "decisão do caso");
        exigir(idPara(decisao).equals(id), "id do caso deve ser " + idPara(decisao) + ", veio " + id);
        naoNulo(trilha, "trilha do caso " + id);
        exigir(!trilha.isEmpty() && trilha.getFirst().acao() == AcaoDeRevisao.ABRIR,
                "a trilha do caso " + id + " deve começar pela abertura");
        trilha = List.copyOf(trilha);
    }

    public static boolean exigeRevisao(Decisao decisao) {
        return FAIXAS_EM_REVISAO.contains(decisao.score().faixa());
    }

    /** Um caso por transação: reavaliar a mesma transação não abre outro caso. */
    public static String idPara(Decisao decisao) {
        return "caso-" + decisao.avaliacao().transacao().id();
    }

    public static Caso abrir(Decisao decisao, Instant em) {
        naoNulo(decisao, "decisão");
        exigir(exigeRevisao(decisao), "decisão da transação " + decisao.avaliacao().transacao().id()
                + " na faixa " + decisao.score().faixa() + " não vai para revisão");
        RegistroDeRevisao abertura = new RegistroDeRevisao(AcaoDeRevisao.ABRIR, SISTEMA,
                "Encaminhado para revisão. " + decisao.score().explicacao(), em, EstadoDoCaso.PENDENTE);
        return new Caso(idPara(decisao), decisao, List.of(abertura));
    }

    public EstadoDoCaso estado() {
        return trilha.getLast().estadoResultante();
    }

    /**
     * Versão do caso: o tamanho da trilha. Como a trilha só cresce, duas
     * versões guardadas do mesmo caso nunca têm o mesmo número.
     */
    public int versao() {
        return trilha.size();
    }

    public Instant abertoEm() {
        return trilha.getFirst().em();
    }

    public Caso aprovar(Usuario revisor, String justificativa, Instant em) {
        return agir(AcaoDeRevisao.APROVAR, EstadoDoCaso.APROVADO, revisor, justificativa, em);
    }

    public Caso recusar(Usuario revisor, String justificativa, Instant em) {
        return agir(AcaoDeRevisao.RECUSAR, EstadoDoCaso.RECUSADO, revisor, justificativa, em);
    }

    public Caso escalar(Usuario revisor, String justificativa, Instant em) {
        return agir(AcaoDeRevisao.ESCALAR, EstadoDoCaso.ESCALADO, revisor, justificativa, em);
    }

    private Caso agir(AcaoDeRevisao acao, EstadoDoCaso destino, Usuario revisor, String justificativa, Instant em) {
        naoNulo(revisor, "revisor");
        texto(justificativa, "justificativa para " + acao.name().toLowerCase() + " o caso " + id);
        naoNulo(em, "instante da ação");
        if (!estado().aceita(acao)) {
            throw new ErroDeConflito("caso " + id + " está " + estado() + " e não aceita " + acao);
        }
        if (!revisor.papel().podeRevisar()) {
            throw new ErroDeAutorizacao("papel " + revisor.papel() + " não revisa casos");
        }
        if (estado() == EstadoDoCaso.ESCALADO && revisor.papel() != Papel.ADMIN) {
            throw new ErroDeAutorizacao("caso " + id + " está ESCALADO e só ADMIN o conclui");
        }
        exigir(!em.isBefore(trilha.getLast().em()),
                "instante da ação no caso " + id + " é anterior ao último registro da trilha");
        List<RegistroDeRevisao> novaTrilha = new ArrayList<>(trilha);
        novaTrilha.add(new RegistroDeRevisao(acao, revisor.nome(), justificativa, em, destino));
        return new Caso(id, decisao, novaTrilha);
    }
}
