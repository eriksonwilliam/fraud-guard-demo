package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.modelo;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.regras.Resultado;
import dev.eriksonwilliam.fraudguard.domain.regras.Velocidade;
import dev.eriksonwilliam.fraudguard.domain.score.Faixa;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.HistoricoEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeDecisoesEmMemoria;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AvaliarTransacaoTest {

    private static final ConjuntoDeRegras CONJUNTO = new ConjuntoDeRegras(7,
            List.of(new Velocidade("R02", true, 1, Duration.ofMinutes(10))));
    private static final ModeloDeScore MODELO = modelo(Map.of("R02", 25));

    private final HistoricoEmMemoria historico = new HistoricoEmMemoria();
    private final RegistroDeDecisoesEmMemoria registro = new RegistroDeDecisoesEmMemoria();
    private final List<TransacaoAvaliada> eventos = new ArrayList<>();
    private final TelemetriaGravada telemetria = new TelemetriaGravada();
    private final AvaliarTransacao avaliar = new AvaliarTransacao(() -> CONJUNTO, () -> MODELO, historico, registro,
            eventos::add, telemetria, new RevisaoHumanaTest.RelogioQueAvanca());

    @Test
    void registraDecisaoAcrescentaAoHistoricoEPublicaEvento() {
        Transacao primeira = transacao("tx-1", T0);

        Decisao decisao = avaliar.executar(primeira);

        assertThat(decisao.avaliacao().versaoDasRegras()).isEqualTo(7);
        assertThat(decisao.versaoDoModeloDeScore()).isEqualTo(1);
        assertThat(decisao.avaliacao().resultado()).isEqualTo(Resultado.SEM_ALERTA);
        assertThat(decisao.score().valor()).isZero();
        assertThat(registro.daTransacao("tx-1")).containsExactly(decisao);
        assertThat(historico.daConta(primeira.contaId()).transacoes()).containsExactly(primeira);
        assertThat(eventos).containsExactly(TransacaoAvaliada.de(decisao));
        // O relógio de teste avança um minuto por leitura: início e fim da avaliação.
        assertThat(telemetria.avisos()).containsExactly("avaliada tx-1 em 60s");
    }

    @Test
    void proximaTransacaoDaContaEnxergaAAnteriorEPontua() {
        avaliar.executar(transacao("tx-1", T0));

        Decisao segunda = avaliar.executar(transacao("tx-2", T0.plusSeconds(30)));

        assertThat(segunda.avaliacao().acionadas()).extracting(RegraAcionada::regraId).containsExactly("R02");
        assertThat(segunda.score().valor()).isEqualTo(25);
        assertThat(segunda.score().faixa()).isEqualTo(Faixa.BAIXO);
    }

    @Test
    void reavaliarDaAMesmaDecisaoEAcrescentaNaTrilha() {
        avaliar.executar(transacao("tx-1", T0));
        Transacao segunda = transacao("tx-2", T0.plusSeconds(30));

        Decisao primeiraVez = avaliar.executar(segunda);
        Decisao segundaVez = avaliar.executar(segunda);

        assertThat(segundaVez).isEqualTo(primeiraVez);
        assertThat(registro.daTransacao("tx-2")).containsExactly(primeiraVez, segundaVez);
        assertThat(historico.daConta(segunda.contaId()).transacoes()).hasSize(2);
    }

    @Test
    void transacaoObrigatoria() {
        assertThatThrownBy(() -> avaliar.executar(null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transação é obrigatório");
        assertThat(eventos).isEmpty();
        assertThat(telemetria.avisos()).isEmpty();
    }
}
