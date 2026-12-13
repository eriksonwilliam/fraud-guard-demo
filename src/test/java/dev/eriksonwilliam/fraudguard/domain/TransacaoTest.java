package dev.eriksonwilliam.fraudguard.domain;

import static dev.eriksonwilliam.fraudguard.Exemplos.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

class TransacaoTest {

    @Test
    void transacaoValidaGuardaOsCampos() {
        Transacao transacao = nova("tx-1", "conta-1", 1, TipoDeTransacao.CREDITO, Canal.MAQUININHA, "mercado", "PT", T0);

        assertThat(transacao.valorEmCentavos()).isEqualTo(1);
        assertThat(transacao.tipo()).isEqualTo(TipoDeTransacao.CREDITO);
        assertThat(transacao.pais()).isEqualTo("PT");
    }

    @Test
    void idEContaSaoObrigatoriosMesmoEmBranco() {
        falha(() -> nova(null, "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", T0),
                "id da transação é obrigatório");
        falha(() -> nova(" ", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", T0),
                "id da transação é obrigatório");
        falha(() -> nova("tx-1", "", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", T0),
                "conta da transação tx-1 é obrigatório");
    }

    @Test
    void valorPrecisaSerPositivo() {
        falha(() -> nova("tx-1", "conta-1", 0, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", T0),
                "valor da transação tx-1 deve ser positivo");
        falha(() -> nova("tx-1", "conta-1", -1, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", T0),
                "valor da transação tx-1 deve ser positivo");
    }

    @Test
    void tipoCanalCategoriaEInstanteSaoObrigatorios() {
        falha(() -> nova("tx-1", "conta-1", 100, null, Canal.INTERNET, "mercado", "BR", T0),
                "tipo da transação tx-1 é obrigatório");
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, null, "mercado", "BR", T0),
                "canal da transação tx-1 é obrigatório");
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, " ", "BR", T0),
                "categoria do comerciante da transação tx-1 é obrigatório");
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BR", null),
                "instante da transação tx-1 é obrigatório");
    }

    @Test
    void paisTemDuasLetrasMaiusculas() {
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", null, T0),
                "país da transação tx-1 é obrigatório");
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "br", T0),
                "país da transação tx-1 deve ter duas letras maiúsculas: br");
        falha(() -> nova("tx-1", "conta-1", 100, TipoDeTransacao.PAGAMENTO, Canal.INTERNET, "mercado", "BRA", T0),
                "país da transação tx-1 deve ter duas letras maiúsculas: BRA");
    }

    private static Transacao nova(String id, String conta, long valor, TipoDeTransacao tipo, Canal canal,
            String categoria, String pais, Instant ocorridaEm) {
        return new Transacao(id, conta, valor, tipo, canal, categoria, pais, ocorridaEm);
    }

    private static void falha(ThrowingCallable construcao, String mensagem) {
        assertThatThrownBy(construcao).isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }
}
