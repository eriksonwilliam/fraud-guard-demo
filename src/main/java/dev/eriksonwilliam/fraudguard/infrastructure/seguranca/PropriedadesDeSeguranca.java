package dev.eriksonwilliam.fraudguard.infrastructure.seguranca;

import dev.eriksonwilliam.fraudguard.domain.Papel;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Usuários fictícios da demonstração e o limite de taxa, em
 * {@code fraudguard.seguranca}. As senhas nunca ficam no repositório: o
 * application.yaml as lê de variáveis de ambiente.
 */
@ConfigurationProperties("fraudguard.seguranca")
record PropriedadesDeSeguranca(List<UsuarioDaDemo> usuarios, LimiteDeTaxa limiteDeTaxa) {

    record UsuarioDaDemo(String nome, Papel papel, String senha) {}

    record LimiteDeTaxa(int capacidade, int reposicaoPorMinuto) {}
}
