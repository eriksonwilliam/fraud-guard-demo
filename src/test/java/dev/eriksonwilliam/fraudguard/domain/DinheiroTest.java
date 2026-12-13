package dev.eriksonwilliam.fraudguard.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DinheiroTest {

    @Test
    void formataCentavosEmReaisComSeparadorDeMilhar() {
        assertThat(Dinheiro.formatar(5)).isEqualTo("R$ 0,05");
        assertThat(Dinheiro.formatar(850_000)).isEqualTo("R$ 8.500,00");
        assertThat(Dinheiro.formatar(123_456_789)).isEqualTo("R$ 1.234.567,89");
    }
}
