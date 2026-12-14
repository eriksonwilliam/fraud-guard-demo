package dev.eriksonwilliam.fraudguard.infrastructure.observabilidade;

import dev.eriksonwilliam.fraudguard.application.MotivoDeRecusa;
import dev.eriksonwilliam.fraudguard.application.Telemetria;
import dev.eriksonwilliam.fraudguard.domain.contencao.Contencao;
import dev.eriksonwilliam.fraudguard.domain.contencao.RegistroDeContencao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.revisao.Caso;
import dev.eriksonwilliam.fraudguard.domain.revisao.RegistroDeRevisao;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cada fato vira uma linha de log estruturado e um incremento de métrica (ADR-006).
 *
 * <p>No log vão só ids fictícios, versões, enums e o nome do usuário de
 * demonstração. Nunca valor em centavos, justificativa, explicação ou
 * credencial: justificativa é texto livre e pode trazer o que não deveria.
 *
 * <p>As etiquetas das métricas são só enums e ids de regra, conjuntos fechados
 * e pequenos. Id de conta, transação ou caso nunca vira etiqueta: cada valor
 * novo criaria uma série nova.
 */
public final class TelemetriaEmLogEMetricas implements Telemetria {

    static final String DECISOES = "fraudguard.decisoes";
    static final String DURACAO_DA_AVALIACAO = "fraudguard.avaliacao.duracao";
    static final String REGRAS_ACIONADAS = "fraudguard.regras.acionadas";
    static final String CASOS_ABERTOS = "fraudguard.casos.abertos";
    static final String REVISOES = "fraudguard.casos.revisoes";
    static final String CONTENCOES = "fraudguard.contencoes";
    static final String RECUSAS = "fraudguard.requisicoes.recusadas";

    private static final Logger LOG = LoggerFactory.getLogger(TelemetriaEmLogEMetricas.class);

    private final MeterRegistry metricas;

    public TelemetriaEmLogEMetricas(MeterRegistry metricas) {
        this.metricas = metricas;
    }

    @Override
    public void transacaoAvaliada(Decisao decisao, Duration duracao) {
        var avaliacao = decisao.avaliacao();
        List<String> regras = avaliacao.acionadas().stream().map(RegraAcionada::regraId).toList();
        String resultado = avaliacao.resultado().name();
        String faixa = decisao.score().faixa().name();
        metricas.counter(DECISOES, "resultado", resultado, "faixa", faixa).increment();
        metricas.timer(DURACAO_DA_AVALIACAO).record(duracao);
        regras.forEach(regra -> metricas.counter(REGRAS_ACIONADAS, "regra", regra).increment());
        LOG.atInfo()
                .addKeyValue("evento", "transacao_avaliada")
                .addKeyValue("transacaoId", avaliacao.transacao().id())
                .addKeyValue("contaId", avaliacao.transacao().contaId())
                .addKeyValue("resultado", resultado)
                .addKeyValue("score", decisao.score().valor())
                .addKeyValue("faixa", faixa)
                .addKeyValue("regrasAcionadas", String.join(",", regras))
                .addKeyValue("versaoDasRegras", avaliacao.versaoDasRegras())
                .addKeyValue("versaoDoModeloDeScore", decisao.versaoDoModeloDeScore())
                .addKeyValue("duracaoMs", duracao.toMillis())
                .log("transação avaliada");
    }

    @Override
    public void casoAberto(Caso caso) {
        String faixa = caso.decisao().score().faixa().name();
        metricas.counter(CASOS_ABERTOS, "faixa", faixa).increment();
        LOG.atInfo()
                .addKeyValue("evento", "caso_aberto")
                .addKeyValue("casoId", caso.id())
                .addKeyValue("transacaoId", caso.decisao().avaliacao().transacao().id())
                .addKeyValue("faixa", faixa)
                .addKeyValue("estado", caso.estado().name())
                .log("caso aberto para revisão humana");
    }

    @Override
    public void casoRevisado(Caso caso) {
        RegistroDeRevisao ultimo = caso.trilha().getLast();
        metricas.counter(REVISOES, "acao", ultimo.acao().name(), "estado", ultimo.estadoResultante().name()).increment();
        LOG.atInfo()
                .addKeyValue("evento", "caso_revisado")
                .addKeyValue("casoId", caso.id())
                .addKeyValue("acao", ultimo.acao().name())
                .addKeyValue("estado", ultimo.estadoResultante().name())
                .addKeyValue("autor", ultimo.autor())
                .addKeyValue("versao", caso.versao())
                .log("caso revisado");
    }

    @Override
    public void contencaoAlterada(Contencao contencao) {
        RegistroDeContencao ultimo = contencao.trilha().getLast();
        metricas.counter(CONTENCOES, "acao", ultimo.acao().name()).increment();
        LOG.atInfo()
                .addKeyValue("evento", "contencao_alterada")
                .addKeyValue("contaId", contencao.contaId())
                .addKeyValue("acao", ultimo.acao().name())
                .addKeyValue("ativa", contencao.ativa())
                .addKeyValue("autor", ultimo.autor())
                .addKeyValue("papel", ultimo.papel().name())
                .addKeyValue("versao", contencao.versao())
                .log("contenção de conta alterada");
    }

    @Override
    public void requisicaoRecusada(MotivoDeRecusa motivo) {
        metricas.counter(RECUSAS, "motivo", motivo.name()).increment();
        LOG.atWarn()
                .addKeyValue("evento", "requisicao_recusada")
                .addKeyValue("motivo", motivo.name())
                .log("requisição recusada");
    }
}
