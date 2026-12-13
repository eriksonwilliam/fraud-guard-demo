package dev.eriksonwilliam.fraudguard.application;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.RegraAcionada;
import dev.eriksonwilliam.fraudguard.domain.regras.Resultado;
import dev.eriksonwilliam.fraudguard.domain.regras.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.domain.regras.Velocidade;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.HistoricoEmMemoria;
import dev.eriksonwilliam.fraudguard.infrastructure.memoria.RegistroDeAvaliacoesEmMemoria;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvaliarTransacaoTest {

    private static final ConjuntoDeRegras CONJUNTO = new ConjuntoDeRegras(7,
            List.of(new Velocidade("R02", true, 1, Duration.ofMinutes(10))));

    private final HistoricoEmMemoria historico = new HistoricoEmMemoria();
    private final RegistroDeAvaliacoesEmMemoria registro = new RegistroDeAvaliacoesEmMemoria();
    private final List<TransacaoAvaliada> eventos = new ArrayList<>();
    private final AvaliarTransacao avaliar = new AvaliarTransacao(() -> CONJUNTO, historico, registro, eventos::add);

    @Test
    void registraAvaliacaoAcrescentaAoHistoricoEPublicaEvento() {
        Transacao primeira = transacao("tx-1", T0);

        Avaliacao avaliacao = avaliar.executar(primeira);

        assertThat(avaliacao.versaoDasRegras()).isEqualTo(7);
        assertThat(avaliacao.resultado()).isEqualTo(Resultado.SEM_ALERTA);
        assertThat(registro.daTransacao("tx-1")).containsExactly(avaliacao);
        assertThat(historico.daConta(primeira.contaId()).transacoes()).containsExactly(primeira);
        assertThat(eventos).containsExactly(TransacaoAvaliada.de(avaliacao));
    }

    @Test
    void proximaTransacaoDaContaEnxergaAAnterior() {
        avaliar.executar(transacao("tx-1", T0));

        Avaliacao segunda = avaliar.executar(transacao("tx-2", T0.plusSeconds(30)));

        assertThat(segunda.acionadas()).extracting(RegraAcionada::regraId).containsExactly("R02");
    }

    @Test
    void reavaliarDaOMesmoResultadoEAcrescentaNaTrilha() {
        avaliar.executar(transacao("tx-1", T0));
        Transacao segunda = transacao("tx-2", T0.plusSeconds(30));

        Avaliacao primeiraVez = avaliar.executar(segunda);
        Avaliacao segundaVez = avaliar.executar(segunda);

        assertThat(segundaVez).isEqualTo(primeiraVez);
        assertThat(registro.daTransacao("tx-2")).containsExactly(primeiraVez, segundaVez);
        assertThat(historico.daConta(segunda.contaId()).transacoes()).hasSize(2);
    }

    @Test
    void transacaoObrigatoria() {
        assertThatThrownBy(() -> avaliar.executar(null))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("transação é obrigatório");
        assertThat(eventos).isEmpty();
    }
}
