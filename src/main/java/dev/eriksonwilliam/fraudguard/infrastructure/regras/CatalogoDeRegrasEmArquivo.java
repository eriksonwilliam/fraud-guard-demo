package dev.eriksonwilliam.fraudguard.infrastructure.regras;

import dev.eriksonwilliam.fraudguard.application.CatalogoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;

/**
 * Carrega a versão ativa uma única vez, na construção: arquivo ausente ou
 * inválido impede a aplicação de subir em vez de falhar na primeira avaliação.
 */
public final class CatalogoDeRegrasEmArquivo implements CatalogoDeRegras {

    private final ConjuntoDeRegras ativo;

    public CatalogoDeRegrasEmArquivo(LeitorDeConjuntoDeRegras leitor, int versaoAtiva) {
        this.ativo = leitor.ler(versaoAtiva);
    }

    @Override
    public ConjuntoDeRegras ativo() {
        return ativo;
    }
}
