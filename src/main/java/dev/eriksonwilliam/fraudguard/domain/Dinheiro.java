package dev.eriksonwilliam.fraudguard.domain;

import java.util.Locale;

/** Formata centavos para leitura humana, sem depender da localidade da máquina. */
public final class Dinheiro {

    private Dinheiro() {
    }

    /** {@code 850000} vira {@code R$ 8.500,00}. */
    public static String formatar(long centavos) {
        String reais = String.format(Locale.ROOT, "%,d", centavos / 100).replace(',', '.');
        return "R$ " + reais + "," + String.format(Locale.ROOT, "%02d", centavos % 100);
    }
}
