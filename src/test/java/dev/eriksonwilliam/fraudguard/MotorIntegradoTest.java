package dev.eriksonwilliam.fraudguard;

import static org.assertj.core.api.Assertions.assertThat;

import dev.eriksonwilliam.fraudguard.application.AvaliarTransacao;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeScore;
import dev.eriksonwilliam.fraudguard.application.HistoricoDeTransacoes;
import dev.eriksonwilliam.fraudguard.application.RegistroDeDecisoes;
import dev.eriksonwilliam.fraudguard.domain.Transacao;
import dev.eriksonwilliam.fraudguard.domain.decisao.Decisao;
import dev.eriksonwilliam.fraudguard.domain.decisao.TransacaoAvaliada;
import dev.eriksonwilliam.fraudguard.domain.regras.MotorDeRegras;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao;
import dev.eriksonwilliam.fraudguard.infrastructure.sintetico.CasosDeDemonstracao.Caso;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/**
 * A aplicação montada pelo Spring: versões ativas de regras e de score lidas
 * dos arquivos, adapters em memória e o evento publicado no barramento da
 * aplicação. Cada caso de demonstração passa pelo caso de uso e precisa dar a
 * mesma decisão que o domínio puro.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@RecordApplicationEvents
@DirtiesContext
class MotorIntegradoTest {

    @Autowired
    private AvaliarTransacao avaliar;

    @Autowired
    private CatalogoDeRegras regras;

    @Autowired
    private CatalogoDeScore score;

    @Autowired
    private HistoricoDeTransacoes historico;

    @Autowired
    private RegistroDeDecisoes registro;

    @Autowired
    private ApplicationEvents eventos;

    @Test
    void casosDeDemonstracaoPeloCasoDeUso() {
        assertThat(regras.ativo().versao()).isEqualTo(1);
        assertThat(score.ativo().versao()).isEqualTo(1);

        for (Caso caso : CasosDeDemonstracao.todos()) {
            for (Transacao anterior : caso.historico().transacoes()) {
                historico.registrar(anterior);
            }

            Decisao decisao = avaliar.executar(caso.transacao());

            Decisao esperada = Decisao.tomar(
                    MotorDeRegras.avaliar(caso.transacao(), caso.historico(), regras.ativo()), score.ativo());
            assertThat(decisao).as(caso.nome()).isEqualTo(esperada);
            assertThat(registro.daTransacao(caso.transacao().id())).containsExactly(decisao);
        }

        assertThat(eventos.stream(TransacaoAvaliada.class))
                .hasSize(CasosDeDemonstracao.todos().size())
                .allSatisfy(evento -> assertThat(evento.versaoDoModeloDeScore()).isEqualTo(1));
    }
}
