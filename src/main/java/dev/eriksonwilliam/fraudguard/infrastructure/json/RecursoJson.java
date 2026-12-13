package dev.eriksonwilliam.fraudguard.infrastructure.json;

import static dev.eriksonwilliam.fraudguard.domain.Validacao.exigir;

import dev.eriksonwilliam.fraudguard.domain.ErroDeValidacao;
import java.io.InputStream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Leitura dos arquivos de configuração versionados (regras, modelo de score).
 * Propriedade desconhecida é erro, para que um parâmetro com o nome errado não
 * seja ignorado em silêncio, e todo problema de leitura vira {@link ErroDeValidacao}.
 */
public final class RecursoJson {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private RecursoJson() {
    }

    public static <T> T doClasspath(String recurso, Class<T> tipo, String descricao) {
        InputStream conteudo = RecursoJson.class.getClassLoader().getResourceAsStream(recurso);
        exigir(conteudo != null, descricao + " não encontrado em " + recurso);
        try {
            // O Jackson fecha o stream ao terminar a leitura (AUTO_CLOSE_SOURCE).
            return JSON.readValue(conteudo, tipo);
        } catch (JacksonException erro) {
            throw ilegivel(descricao, erro);
        }
    }

    public static <T> T deTexto(String json, Class<T> tipo, String descricao) {
        try {
            return JSON.readValue(json, tipo);
        } catch (JacksonException erro) {
            throw ilegivel(descricao, erro);
        }
    }

    private static ErroDeValidacao ilegivel(String descricao, JacksonException erro) {
        return new ErroDeValidacao(descricao + " ilegível: " + erro.getOriginalMessage(), erro);
    }
}
