package dev.eriksonwilliam.fraudguard.domain.regras;

import static dev.eriksonwilliam.fraudguard.Exemplos.semHistorico;
import static dev.eriksonwilliam.fraudguard.Exemplos.transacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class HorarioAtipicoTest {

    @Test
    void faixaNoMesmoDiaIncluiOInicioEExcluiOFim() {
        HorarioAtipico regra = new HorarioAtipico("R03", true, 4, 8);

        assertThat(aciona(regra, "03:59")).isFalse();
        assertThat(aciona(regra, "04:00")).isTrue();
        assertThat(aciona(regra, "07:59")).isTrue();
        assertThat(aciona(regra, "08:00")).isFalse();
    }

    @Test
    void faixaQueAtravessaAMeiaNoite() {
        HorarioAtipico regra = new HorarioAtipico("R03", true, 22, 3);

        assertThat(aciona(regra, "21:59")).isFalse();
        assertThat(aciona(regra, "22:00")).isTrue();
        assertThat(aciona(regra, "02:59")).isTrue();
        assertThat(aciona(regra, "03:00")).isFalse();
    }

    @Test
    void evidenciaTrazAHoraEAFaixaEmUtc() {
        assertThat(new HorarioAtipico("R03", true, 4, 8).avaliar(transacao("tx", em("05:30")), semHistorico()))
                .contains(new RegraAcionada("R03", "Horário atípico", "05h UTC, dentro da faixa 04h–08h UTC"));
    }

    @Test
    void horasForaDoIntervaloOuIguaisSaoRecusadas() {
        recusa(-1, 8, "regra R03: horaInicio deve estar entre 0 e 23");
        recusa(24, 8, "regra R03: horaInicio deve estar entre 0 e 23");
        recusa(4, -1, "regra R03: horaFim deve estar entre 0 e 23");
        recusa(4, 24, "regra R03: horaFim deve estar entre 0 e 23");
        recusa(5, 5, "regra R03: horaInicio e horaFim não podem ser iguais");
        assertThatThrownBy(() -> new HorarioAtipico(" ", true, 1, 2))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("id da regra é obrigatório");
    }

    @Test
    void extremosValidosSaoAceitos() {
        assertThat(new HorarioAtipico("R03", true, 0, 23).horaFim()).isEqualTo(23);
    }

    private static boolean aciona(HorarioAtipico regra, String hora) {
        return regra.avaliar(transacao("tx", em(hora)), semHistorico()).isPresent();
    }

    private static Instant em(String hora) {
        return Instant.parse("2026-12-01T" + hora + ":00Z");
    }

    private static void recusa(int inicio, int fim, String mensagem) {
        assertThatThrownBy(() -> new HorarioAtipico("R03", true, inicio, fim))
                .isInstanceOf(ErroDeValidacao.class).hasMessage(mensagem);
    }
}
