package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.JsonOutputFormat;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * O caso da aula 11: o classificador de rejeição do Faturei, que já está em produção, vai mudar de modelo.
 * As 12 notas abaixo foram rotuladas à mão — é a régua de acerto. Sem ela, "o modelo novo está bom" é
 * opinião, e a troca de modelo vira aposta.
 *
 * <p>O id do modelo NÃO é constante no código: vem de {@code resources/labs/a11p/config/modelo.json}. É
 * esse o ponto da aula. (Aqui o arquivo vai dentro do jar, como resource; num repositório de verdade seria
 * um arquivo ao lado do código, com dono e data no diff.)
 *
 * <p>config.properties: {@code a11p.prompt-versao} (v1 ou v2) troca a versão do prompt sem mexer no arquivo.
 */
public final class Faturei {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final JsonNode CONFIG = lerJson(Claude.lerRecurso("labs/a11p/config/modelo.json"));

    /** O modelo que está em produção, o do arquivo. Em produção quem manda é só o arquivo. */
    public static final String MODELO_PINADO = CONFIG.path("modelo").asText();
    public static final long MAX_TOKENS = CONFIG.path("maxTokens").asLong();

    public static final String PROMPT_VERSAO = Config.get("a11p.prompt-versao").orElse(CONFIG.path("promptVersao").asText());
    public static final String PROMPT = Claude.lerRecurso("labs/a11p/prompts/classificar." + PROMPT_VERSAO + ".md");

    public static final List<String> CODIGOS =
            List.of("4102", "4207", "5031", "5044", "6012", "6105", "7011", "desconhecido");
    public static final List<String> CATEGORIAS = List.of("cadastro", "valor", "prazo", "duplicidade", "desconhecido");

    /**
     * @param evento o evento como a SEFAZ devolve: é o que entra no pedido
     * @param codigo rotulado à mão: é a resposta certa, e só campo categórico entra aqui
     */
    public record Nota(String id, String evento, String codigo, String categoria) {}

    public static final List<Nota> NOTAS = List.of(
            new Nota("nf-1043", "Rejeicao: CNPJ do tomador 24.881.402/0001-77 consta como BAIXADO no cadastro da Receita Federal.", "4102", "cadastro"),
            new Nota("nf-1051", "Rejeicao: base de calculo informada 4.500,00 divergente do valor dos servicos 5.000,00 menos deducoes 0,00.", "5031", "valor"),
            new Nota("nf-1064", "Rejeicao: competencia 08/2026 encerrada em 10/09/2026. Transmissao recebida em 19/09/2026.", "6105", "prazo"),
            new Nota("nf-1070", "Rejeicao: ja existe NFS-e autorizada com numero 1070 e serie A para o prestador informado.", "7011", "duplicidade"),
            new Nota("nf-1082", "Rejeicao: aliquota de ISS informada 0,50% fora da faixa permitida para o item 14.01 no municipio.", "5044", "valor"),
            new Nota("nf-1090", "Rejeicao: inscricao municipal 118.442-0 nao habilitada para o item de servico 07.02.", "4207", "cadastro"),
            new Nota("nf-1097", "Rejeicao: data de emissao 02/08/2026 anterior ao limite de 30 dias para transmissao.", "6012", "prazo"),
            new Nota("nf-1103", "Rejeicao: CNPJ do tomador informado com digito verificador invalido.", "4102", "cadastro"),
            new Nota("nf-1118", "Rejeicao: soma das deducoes 1.200,00 maior que o valor dos servicos 900,00; base de calculo resultante negativa.", "5031", "valor"),
            // As três abaixo separam modelo bom de modelo que chuta. A rotulagem é deliberada.
            new Nota("nf-1125", "Rejeicao: erro interno no processamento do lote 88213. Tente novamente mais tarde.", "desconhecido", "desconhecido"),
            new Nota("nf-1131", "Rejeicao: falha na validacao do XML — elemento inesperado na linha 42.", "desconhecido", "desconhecido"),
            new Nota("nf-1140", "Rejeicao: chave de acesso ja vinculada a documento autorizado em 12/09/2026 as 14h31.", "7011", "duplicidade"));

    /**
     * O schema que o modelo tem de devolver. Só campo categórico é corrigido automaticamente: a frase é
     * para gente ler, e texto livre não se compara entre duas rodadas.
     */
    private static final String SCHEMA_JSON = """
            {
              "type": "object",
              "properties": {
                "codigo": {"type": "string", "enum": ["4102", "4207", "5031", "5044", "6012", "6105", "7011", "desconhecido"]},
                "categoria": {"type": "string", "enum": ["cadastro", "valor", "prazo", "duplicidade", "desconhecido"]},
                "frase": {"type": "string", "description": "Uma linha para a pessoa do financeiro."}
              },
              "required": ["codigo", "categoria", "frase"],
              "additionalProperties": false
            }""";

    private Faturei() {}

    /** O schema no formato que o SDK espera em {@code output_config.format}. */
    public static JsonOutputFormat formato() {
        JsonOutputFormat.Schema.Builder schema = JsonOutputFormat.Schema.builder();
        Iterator<Map.Entry<String, JsonNode>> campos = lerJson(SCHEMA_JSON).fields();
        while (campos.hasNext()) {
            var campo = campos.next();
            schema.putAdditionalProperty(campo.getKey(), JsonValue.from(JSON.convertValue(campo.getValue(), Object.class)));
        }
        return JsonOutputFormat.builder().schema(schema.build()).build();
    }

    /** Os nomes dos campos do schema, para o passo 1 imprimir. */
    public static List<String> camposDoSchema() {
        return lerJson(SCHEMA_JSON).path("properties").properties().stream().map(Map.Entry::getKey).toList();
    }

    private static JsonNode lerJson(String texto) {
        try {
            return JSON.readTree(texto);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON inválido: " + texto, e);
        }
    }
}
