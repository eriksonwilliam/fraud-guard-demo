package dev.eriksonwilliam.fraudguard.infrastructure.memoria;

import static dev.eriksonwilliam.fraudguard.Exemplos.CONTA;
import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.domain.Canal;
import dev.eriksonwilliam.fraudguard.domain.TipoDeTransacao;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import java.util.List;
import org.junit.jupiter.api.Test;

class AdaptersEmMemoriaTest {

    @Test
    void historicoDeContaDesconhecidaEVazio() {
        assertThat(new HistoricoEmMemoria().daConta("ninguem").transacoes()).isEmpty();
    }

    @Test
    void historicoEIdempotenteSeparaContasEPreservaOrdem() {
        HistoricoEmMemoria historico = new HistoricoEmMemoria();
        Transacao a = transacao("a", T0);
        Transacao b = transacao("b", T0.plusSeconds(1));
        Transacao deOutra = new Transacao("c", "outra", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET,
                "mercado", "BR", T0);

        historico.registrar(a);
        historico.registrar(b);
        historico.registrar(a);
        historico.registrar(deOutra);

        assertThat(historico.daConta(CONTA).transacoes()).containsExactly(a, b);
        assertThat(historico.daConta("outra").transacoes()).containsExactly(deOutra);
    }

    @Test
    void registroSoAcrescentaEFiltraPorTransacao() {
        RegistroDeAvaliacoesEmMemoria registro = new RegistroDeAvaliacoesEmMemoria();
        Avaliacao primeira = new Avaliacao(transacao("a", T0), 1, List.of());
        Avaliacao outra = new Avaliacao(transacao("b", T0), 1, List.of());
        Avaliacao reavaliacao = new Avaliacao(transacao("a", T0), 2, List.of());

        registro.registrar(primeira);
        registro.registrar(outra);
        registro.registrar(reavaliacao);

        assertThat(registro.daTransacao("a")).containsExactly(primeira, reavaliacao);
        assertThat(registro.daTransacao("nenhuma")).isEmpty();
    }
}
