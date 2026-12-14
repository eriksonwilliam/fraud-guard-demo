package dev.eriksonwilliam.fraudguard.infrastructure.http;

import dev.eriksonwilliam.fraudguard.domain.Papel;
import dev.eriksonwilliam.fraudguard.domain.contencao.AcaoDeContencao;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.contencao.RegistroDeContencao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.revisao.AcaoDeRevisao;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.EstadoDoCaso;
import dev.eriksonwilliam.fraudguard.domain.revisao.RegistroDeRevisao;
import dev.eriksonwilliam.fraudguard.domain.score.Contribuicao;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import java.time.Instant;
import java.util.List;

/**
 * Corpos de resposta da API. O domínio não sai direto: mudar um record do
 * domínio não muda o contrato sem que estes tipos mudem junto.
 */
final class Respostas {

    private Respostas() {
    }

    record DecisaoResposta(
            String transacaoId,
            int score,
            Faixa faixa,
            String explicacao,
            List<ContribuicaoResposta> contribuicoes,
            List<RegraAcionadaResposta> regrasAcionadas,
            int versaoDasRegras,
            int versaoDoModeloDeScore) {

        static DecisaoResposta de(Decisao decisao) {
            return new DecisaoResposta(
                    decisao.avaliacao().transacao().id(),
                    decisao.score().valor(),
                    decisao.score().faixa(),
                    decisao.score().explicacao(),
                    decisao.score().contribuicoes().stream().map(ContribuicaoResposta::de).toList(),
                    decisao.avaliacao().acionadas().stream().map(RegraAcionadaResposta::de).toList(),
                    decisao.avaliacao().versaoDasRegras(),
                    decisao.versaoDoModeloDeScore());
        }
    }

    /**
     * Resposta de {@code POST /avaliacoes}: a decisão, o caso se ela foi para
     * revisão, e se a conta está sob contenção. A contenção é simulada: não
     * muda o score, só fica visível a quem avalia.
     */
    record AvaliacaoResposta(DecisaoResposta decisao, String casoId, boolean contaContida) {}

    record ContribuicaoResposta(String regraId, String motivo, int pontos) {

        static ContribuicaoResposta de(Contribuicao contribuicao) {
            return new ContribuicaoResposta(contribuicao.regraId(), contribuicao.motivo(), contribuicao.pontos());
        }
    }

    record RegraAcionadaResposta(String regraId, String motivo, String evidencia) {

        static RegraAcionadaResposta de(RegraAcionada regra) {
            return new RegraAcionadaResposta(regra.regraId(), regra.motivo(), regra.evidencia());
        }
    }

    /** Linha da fila. */
    record CasoResumo(String id, String transacaoId, EstadoDoCaso estado, int score, Faixa faixa, Instant abertoEm) {

        static CasoResumo de(Caso caso) {
            return new CasoResumo(caso.id(), caso.decisao().avaliacao().transacao().id(), caso.estado(),
                    caso.decisao().score().valor(), caso.decisao().score().faixa(), caso.abertoEm());
        }
    }

    /** Caso completo: a decisão que o abriu e a trilha inteira. */
    record CasoDetalhe(String id, EstadoDoCaso estado, DecisaoResposta decisao, List<RegistroResposta> trilha) {

        static CasoDetalhe de(Caso caso) {
            return new CasoDetalhe(caso.id(), caso.estado(), DecisaoResposta.de(caso.decisao()),
                    caso.trilha().stream().map(RegistroResposta::de).toList());
        }
    }

    /** Contenção de uma conta, com a auditoria completa. */
    record ContencaoResposta(String contaId, boolean ativa, List<RegistroDeContencaoResposta> trilha) {

        static ContencaoResposta de(Contencao contencao) {
            return new ContencaoResposta(contencao.contaId(), contencao.ativa(),
                    contencao.trilha().stream().map(RegistroDeContencaoResposta::de).toList());
        }
    }

    record RegistroDeContencaoResposta(AcaoDeContencao acao, String autor, Papel papel, String justificativa, Instant em) {

        static RegistroDeContencaoResposta de(RegistroDeContencao registro) {
            return new RegistroDeContencaoResposta(
                    registro.acao(), registro.autor(), registro.papel(), registro.justificativa(), registro.em());
        }
    }

    record RegistroResposta(
            AcaoDeRevisao acao, String autor, String justificativa, Instant em, EstadoDoCaso estadoResultante) {

        static RegistroResposta de(RegistroDeRevisao registro) {
            return new RegistroResposta(registro.acao(), registro.autor(), registro.justificativa(), registro.em(),
                    registro.estadoResultante());
        }
    }
}
