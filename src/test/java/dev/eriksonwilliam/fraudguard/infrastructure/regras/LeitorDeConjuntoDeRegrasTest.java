package dev.eriksonwilliam.fraudguard.infrastructure.regras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.CategoriaDeRisco;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.HorarioAtipico;
import dev.eriksonwilliam.fraudguard.domain.regras.PaisForaDoHabitual;
import dev.eriksonwilliam.fraudguard.domain.regras.ValorAcimaDoLimite;
import dev.eriksonwilliam.fraudguard.domain.regras.Velocidade;
import java.time.Duration;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class LeitorDeConjuntoDeRegrasTest {

    private final LeitorDeConjuntoDeRegras leitor = new LeitorDeConjuntoDeRegras("regras");

    @Test
    void leAVersaoPublicadaComTodosOsParametros() {
        ConjuntoDeRegras v1 = leitor.ler(1);

        assertThat(v1.versao()).isEqualTo(1);
        assertThat(v1.regras()).containsExactly(
                new ValorAcimaDoLimite("R01-valor-acima-do-limite", true, 500_000),
                new Velocidade("R02-velocidade", true, 5, Duration.ofMinutes(10)),
                new HorarioAtipico("R03-horario-atipico", true, 4, 8),
                new PaisForaDoHabitual("R04-pais-fora-do-habitual", true),
                new CategoriaDeRisco("R05-categoria-de-risco", true,
                        new TreeSet<>(Set.of("apostas", "criptoativos", "joias"))));
    }

    @Test
    void catalogoEntregaAVersaoLidaNaConstrucao() {
        assertThat(new CatalogoDeRegrasEmArquivo(leitor, 1).ativo()).isEqualTo(leitor.ler(1));
    }

    @Test
    void versaoInexistenteImpedeASubida() {
        assertThatThrownBy(() -> new CatalogoDeRegrasEmArquivo(leitor, 99))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessage("conjunto de regras v99 não encontrado em regras/conjunto-v99.json");
    }

    @Test
    void arquivoIlegivelNoClasspath() {
        assertThatThrownBy(() -> new LeitorDeConjuntoDeRegras("regras-ilegiveis").ler(1))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessageStartingWith("conjunto de regras v1 ilegível: ");
    }

    @Test
    void pastaObrigatoria() {
        assertThatThrownBy(() -> new LeitorDeConjuntoDeRegras(" "))
                .isInstanceOf(ErroDeValidacao.class).hasMessage("pasta das regras é obrigatório");
    }

    @Test
    void regraSemParametrosEInativaSaoAceitas() {
        ConjuntoDeRegras conjunto = LeitorDeConjuntoDeRegras.interpretar("""
                {"versao": 2, "regras": [{"id": "R04", "tipo": "PAIS_FORA_DO_HABITUAL", "ativa": false}]}
                """, 2);

        assertThat(conjunto.regras()).containsExactly(new PaisForaDoHabitual("R04", false));
    }

    @Test
    void jsonMalformadoOuComPropriedadeDesconhecida() {
        recusa("{", "conjunto de regras v1 ilegível: ");
        recusa("""
                {"versao": 1, "regras": [{"id": "R01", "tipo": "VALOR_ACIMA_DO_LIMITE", "ativa": true,
                  "parametros": {"limite": 10}}]}
                """, "conjunto de regras v1 ilegível: ");
    }

    @Test
    void versaoDoArquivoPrecisaBaterComAVersaoPedida() {
        recusa("{\"regras\": []}", "versão no arquivo do conjunto v1 é obrigatório");
        recusa("{\"versao\": 2, \"regras\": []}", "o arquivo do conjunto v1 declara a versão 2");
        recusa("{\"versao\": 1}", "regras da versão 1 é obrigatório");
    }

    @Test
    void camposDaRegraSaoObrigatorios() {
        recusa("{\"versao\": 1, \"regras\": [null]}", "regra no arquivo é obrigatório");
        recusa(regra("{\"tipo\": \"PAIS_FORA_DO_HABITUAL\", \"ativa\": true}"), "id da regra é obrigatório");
        recusa(regra("{\"id\": \"R04\", \"tipo\": \"PAIS_FORA_DO_HABITUAL\"}"), "regra R04: ativa é obrigatório");
        recusa(regra("{\"id\": \"R04\", \"ativa\": true}"), "regra R04: tipo é obrigatório");
        recusa(regra("{\"id\": \"R09\", \"tipo\": \"LUA_CHEIA\", \"ativa\": true}"),
                "regra R09: tipo desconhecido LUA_CHEIA");
    }

    @Test
    void parametroAusenteDizQualFalta() {
        recusa(regra("{\"id\": \"R01\", \"tipo\": \"VALOR_ACIMA_DO_LIMITE\", \"ativa\": true}"),
                "regra R01: parâmetro limiteEmCentavos é obrigatório");
        recusa(regra("{\"id\": \"R02\", \"tipo\": \"VELOCIDADE\", \"ativa\": true, \"parametros\": {\"maximoNaJanela\": 3}}"),
                "regra R02: parâmetro janela é obrigatório");
        recusa(regra("{\"id\": \"R03\", \"tipo\": \"HORARIO_ATIPICO\", \"ativa\": true, \"parametros\": {\"horaInicio\": 3}}"),
                "regra R03: parâmetro horaFim é obrigatório");
        recusa(regra("{\"id\": \"R05\", \"tipo\": \"CATEGORIA_DE_RISCO\", \"ativa\": true, \"parametros\": {}}"),
                "regra R05: parâmetro categorias é obrigatório");
    }

    @Test
    void janelaPrecisaSerDuracaoIso() {
        recusa(regra("{\"id\": \"R02\", \"tipo\": \"VELOCIDADE\", \"ativa\": true,"
                        + " \"parametros\": {\"maximoNaJanela\": 3, \"janela\": \"dez minutos\"}}"),
                "regra R02: janela não é uma duração ISO-8601: dez minutos");
    }

    @Test
    void validacaoDoDominioValeParaOArquivo() {
        recusa(regra("{\"id\": \"R01\", \"tipo\": \"VALOR_ACIMA_DO_LIMITE\", \"ativa\": true,"
                        + " \"parametros\": {\"limiteEmCentavos\": 0}}"),
                "regra R01: limiteEmCentavos deve ser positivo");
    }

    private static String regra(String regra) {
        return "{\"versao\": 1, \"regras\": [" + regra + "]}";
    }

    private static void recusa(String json, String inicioDaMensagem) {
        assertThatThrownBy(() -> LeitorDeConjuntoDeRegras.interpretar(json, 1))
                .isInstanceOf(ErroDeValidacao.class)
                .hasMessageStartingWith(inicioDaMensagem);
    }
}
