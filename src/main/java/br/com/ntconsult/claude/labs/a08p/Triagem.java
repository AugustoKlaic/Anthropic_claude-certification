package br.com.ntconsult.claude.labs.a08p;

import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.JsonOutputFormat;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * O que as duas arquiteturas precisam devolver no fim. É o mesmo schema no workflow e no agente,
 * senão a comparação de acerto não vale.
 *
 * <p>No TypeScript quem confere é o zod. Em Java a conferência é {@link #ler}, escrita à mão com Jackson,
 * e o resultado é o mesmo: forma, tamanho e valores permitidos. Esse é o "gate" do workflow.
 */
public record Triagem(Categoria categoria, Prioridade prioridade, String resumo, String clienteId) {

    // Em minúsculas de propósito: são exatamente os valores que a API devolve no JSON.
    public enum Categoria { cobranca, acesso, bug, pedido }

    public enum Prioridade { baixa, media, alta }

    /**
     * O mesmo schema em JSON Schema, escrito à mão, para o output_config.format. Sem minLength/maxLength,
     * que a gramática não aceita: quem confere o tamanho do resumo é {@link #ler}.
     */
    public static final String SCHEMA_JSON = """
            {
              "type": "object",
              "properties": {
                "categoria": {"type": "string", "enum": ["cobranca", "acesso", "bug", "pedido"]},
                "prioridade": {"type": "string", "enum": ["baixa", "media", "alta"]},
                "resumo": {"type": "string", "description": "Uma frase curta sobre o que o cliente pediu."},
                "cliente_id": {"type": ["string", "null"], "description": "O código do cliente como aparece no ticket, ou null."}
              },
              "required": ["categoria", "prioridade", "resumo", "cliente_id"],
              "additionalProperties": false
            }""";

    private static final ObjectMapper JSON = new ObjectMapper();

    /** O {@link #SCHEMA_JSON} no formato que o SDK espera em {@code output_config.format}. */
    public static JsonOutputFormat formato() {
        try {
            JsonOutputFormat.Schema.Builder schema = JsonOutputFormat.Schema.builder();
            Iterator<Map.Entry<String, JsonNode>> campos = JSON.readTree(SCHEMA_JSON).fields();
            while (campos.hasNext()) {
                var campo = campos.next();
                schema.putAdditionalProperty(campo.getKey(), JsonValue.from(JSON.convertValue(campo.getValue(), Object.class)));
            }
            return JsonOutputFormat.builder().schema(schema.build()).build();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * O gate: transforma o texto em {@link Triagem} ou lança {@link IllegalArgumentException} dizendo o que
     * está errado. É código, não modelo: se não passar aqui, a linha para e ninguém responde errado.
     */
    public static Triagem ler(String texto) {
        JsonNode bruto;
        try {
            bruto = JSON.readTree(texto);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("não é JSON");
        }
        if (bruto == null || !bruto.isObject()) {
            throw new IllegalArgumentException("não é um objeto JSON");
        }

        List<String> erros = new ArrayList<>();
        Categoria categoria = valor(bruto, "categoria", Categoria.class, erros);
        Prioridade prioridade = valor(bruto, "prioridade", Prioridade.class, erros);
        String resumo = texto(bruto, "resumo", false, erros);
        String clienteId = texto(bruto, "cliente_id", true, erros);
        if (resumo != null && (resumo.length() < 5 || resumo.length() > 240)) {
            erros.add("resumo: deve ter de 5 a 240 caracteres (veio " + resumo.length() + ")");
        }
        if (!erros.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", erros));
        }
        return new Triagem(categoria, prioridade, resumo, clienteId);
    }

    // Sem normalizar maiúscula: o zod também não normaliza. Valor fora da lista falha.
    private static <E extends Enum<E>> E valor(JsonNode o, String campo, Class<E> tipo, List<String> erros) {
        JsonNode n = o.get(campo);
        if (n == null || !n.isTextual()) {
            erros.add(campo + ": obrigatório, texto");
            return null;
        }
        try {
            return Enum.valueOf(tipo, n.asText());
        } catch (IllegalArgumentException e) {
            erros.add(campo + ": valor fora da lista (" + n.asText() + ")");
            return null;
        }
    }

    private static String texto(JsonNode o, String campo, boolean aceitaNull, List<String> erros) {
        JsonNode n = o.get(campo);
        if (n != null && n.isNull() && aceitaNull) {
            return null;
        }
        if (n == null || !n.isTextual()) {
            erros.add(campo + ": obrigatório, " + (aceitaNull ? "texto ou null" : "texto"));
            return null;
        }
        return n.asText();
    }
}
