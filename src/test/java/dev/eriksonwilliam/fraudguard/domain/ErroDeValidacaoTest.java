package dev.eriksonwilliam.fraudguard.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ErroDeValidacaoTest {

    @Test
    void preservaMensagemECausa() {
        IllegalArgumentException causa = new IllegalArgumentException("origem");
        ErroDeValidacao erro = new ErroDeValidacao("inválido", causa);

        assertThat(erro).hasMessage("inválido").hasCause(causa);
    }
}
