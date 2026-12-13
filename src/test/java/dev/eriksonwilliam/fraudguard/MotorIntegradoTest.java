package dev.eriksonwilliam.fraudguard;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.application.RegistroDeAvaliacoes;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.regras.Avaliacao;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao.Caso;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/**
 * A aplicação montada pelo Spring: versão ativa lida do arquivo, adapters em
 * memória e o evento publicado no barramento da aplicação. Cada caso de
 * demonstração passa pelo caso de uso e precisa dar o mesmo resultado que o
 * motor puro.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@RecordApplicationEvents
class MotorIntegradoTest {

    @Autowired
    private AvaliarTransacao avaliar;

    @Autowired
    private CatalogoDeRegras catalogo;

    @Autowired
    private HistoricoDeTransacoes historico;

    @Autowired
    private RegistroDeAvaliacoes registro;

    @Autowired
    private ApplicationEvents eventos;

    @Test
    void casosDeDemonstracaoPeloCasoDeUso() {
        assertThat(catalogo.ativo().versao()).isEqualTo(1);

        for (Caso caso : CasosDeDemonstracao.todos()) {
            for (Transacao anterior : caso.historico().transacoes()) {
                historico.registrar(anterior);
            }

            Avaliacao avaliacao = avaliar.executar(caso.transacao());

            assertThat(avaliacao).as(caso.nome())
                    .isEqualTo(MotorDeRegras.avaliar(caso.transacao(), caso.historico(), catalogo.ativo()));
            assertThat(registro.daTransacao(caso.transacao().id())).containsExactly(avaliacao);
        }

        assertThat(eventos.stream(TransacaoAvaliada.class)).hasSize(CasosDeDemonstracao.todos().size());
    }
}
