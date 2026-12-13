package dev.eriksonwilliam.fraudguard.infrastructure.score;

import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.application.CatalogoDeScore;
import dev.eriksonwilliam.fraudguard.domain.score.ModeloDeScore;

/**
 * Carrega a versão ativa do modelo uma única vez e a confere contra as regras
 * em vigor: regra ativa sem peso, ou peso de regra inexistente, impede a
 * aplicação de subir em vez de falhar na primeira transação.
 */
public final class CatalogoDeScoreEmArquivo implements CatalogoDeScore {

    private final ModeloDeScore ativo;

    public CatalogoDeScoreEmArquivo(LeitorDeModeloDeScore leitor, int versaoAtiva, CatalogoDeRegras regras) {
        ModeloDeScore modelo = leitor.ler(versaoAtiva);
        modelo.validarContra(regras.ativo());
        this.ativo = modelo;
    }

    @Override
    public ModeloDeScore ativo() {
        return ativo;
    }
}
