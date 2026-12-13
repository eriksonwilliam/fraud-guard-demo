package dev.eriksonwilliam.fraudguard.infrastructure.regras;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.naoNulo;
import static dev.eriksonwilliam.fraudguard.domain.Validacao.texto;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import dev.eriksonwilliam.fraudguard.domain.regras.CategoriaDeRisco;
import dev.eriksonwilliam.fraudguard.domain.regras.ConjuntoDeRegras;
import dev.eriksonwilliam.fraudguard.domain.regras.HorarioAtipico;
import dev.eriksonwilliam.fraudguard.domain.regras.PaisForaDoHabitual;
import dev.eriksonwilliam.fraudguard.domain.regras.Regra;
import dev.eriksonwilliam.fraudguard.domain.regras.ValorAcimaDoLimite;
import dev.eriksonwilliam.fraudguard.domain.regras.Velocidade;
import java.io.InputStream;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.TreeSet;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lê uma versão do conjunto de regras de {@code <pasta>/conjunto-v<N>.json} no
 * classpath. Cada versão publicada é imutável (ver ADR-001): mudar regra ou
 * parâmetro é publicar a versão seguinte. Propriedade desconhecida no arquivo
 * é erro, para que um parâmetro com o nome errado não seja ignorado em silêncio.
 */
public final class LeitorDeConjuntoDeRegras {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static final Parametros SEM_PARAMETROS = new Parametros(null, null, null, null, null, null);

    private final String pasta;

    public LeitorDeConjuntoDeRegras(String pasta) {
        this.pasta = texto(pasta, "pasta das regras");
    }

    public ConjuntoDeRegras ler(int versao) {
        String recurso = pasta + "/conjunto-v" + versao + ".json";
        InputStream conteudo = LeitorDeConjuntoDeRegras.class.getClassLoader().getResourceAsStream(recurso);
        exigir(conteudo != null, "conjunto de regras v" + versao + " não encontrado em " + recurso);
        try {
            // O Jackson fecha o stream ao terminar a leitura (AUTO_CLOSE_SOURCE).
            return converter(JSON.readValue(conteudo, Arquivo.class), versao);
        } catch (JacksonException erro) {
            throw new ErroDeValidacao("conjunto de regras v" + versao + " ilegível: " + erro.getOriginalMessage(), erro);
        }
    }

    static ConjuntoDeRegras interpretar(String json, int versaoEsperada) {
        try {
            return converter(JSON.readValue(json, Arquivo.class), versaoEsperada);
        } catch (JacksonException erro) {
            throw new ErroDeValidacao(
                    "conjunto de regras v" + versaoEsperada + " ilegível: " + erro.getOriginalMessage(), erro);
        }
    }

    private static ConjuntoDeRegras converter(Arquivo arquivo, int versaoEsperada) {
        naoNulo(arquivo.versao(), "versão no arquivo do conjunto v" + versaoEsperada);
        exigir(arquivo.versao() == versaoEsperada,
                "o arquivo do conjunto v" + versaoEsperada + " declara a versão " + arquivo.versao());
        naoNulo(arquivo.regras(), "regras da versão " + versaoEsperada);
        List<Regra> regras = arquivo.regras().stream().map(LeitorDeConjuntoDeRegras::paraRegra).toList();
        return new ConjuntoDeRegras(arquivo.versao(), regras);
    }

    private static Regra paraRegra(RegraNoArquivo regra) {
        naoNulo(regra, "regra no arquivo");
        String id = texto(regra.id(), "id da regra");
        boolean ativa = naoNulo(regra.ativa(), "regra " + id + ": ativa");
        String tipo = texto(regra.tipo(), "regra " + id + ": tipo");
        Parametros parametros = regra.parametros() == null ? SEM_PARAMETROS : regra.parametros();
        return switch (tipo) {
            case "VALOR_ACIMA_DO_LIMITE" -> new ValorAcimaDoLimite(
                    id, ativa, parametro(parametros.limiteEmCentavos(), id, "limiteEmCentavos"));
            case "VELOCIDADE" -> new Velocidade(
                    id, ativa,
                    parametro(parametros.maximoNaJanela(), id, "maximoNaJanela"),
                    duracao(parametro(parametros.janela(), id, "janela"), id));
            case "HORARIO_ATIPICO" -> new HorarioAtipico(
                    id, ativa,
                    parametro(parametros.horaInicio(), id, "horaInicio"),
                    parametro(parametros.horaFim(), id, "horaFim"));
            case "PAIS_FORA_DO_HABITUAL" -> new PaisForaDoHabitual(id, ativa);
            case "CATEGORIA_DE_RISCO" -> new CategoriaDeRisco(
                    id, ativa, new TreeSet<>(parametro(parametros.categorias(), id, "categorias")));
            default -> throw new ErroDeValidacao("regra " + id + ": tipo desconhecido " + tipo);
        };
    }

    private static <T> T parametro(T valor, String regraId, String nome) {
        return naoNulo(valor, "regra " + regraId + ": parâmetro " + nome);
    }

    private static Duration duracao(String valor, String regraId) {
        try {
            return Duration.parse(valor);
        } catch (DateTimeParseException erro) {
            throw new ErroDeValidacao("regra " + regraId + ": janela não é uma duração ISO-8601: " + valor, erro);
        }
    }

    record Arquivo(Integer versao, List<RegraNoArquivo> regras) {
    }

    record RegraNoArquivo(String id, String tipo, Boolean ativa, Parametros parametros) {
    }

    record Parametros(
            Long limiteEmCentavos,
            Integer maximoNaJanela,
            String janela,
            Integer horaInicio,
            Integer horaFim,
            List<String> categorias) {
    }
}
