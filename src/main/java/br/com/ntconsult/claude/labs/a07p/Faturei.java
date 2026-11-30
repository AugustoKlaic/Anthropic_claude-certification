package br.com.ntconsult.claude.labs.a07p;

import br.com.ntconsult.claude.commons.Config;
import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaTool;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * O caso da aula 7: o conciliador do Faturei. De madrugada ele pega as notas rejeitadas do dia,
 * busca o evento da SEFAZ de cada uma e diz o que fazer. É o loop da aula 5, só que muitas voltas.
 *
 * <p>A compactação (passo 3) NÃO está disponível no Haiku 4.5: a página Compaction lista os modelos.
 * Por isso o lab inteiro roda no Sonnet 5, para os quatro passos serem comparáveis entre si.
 */
public final class Faturei {

    public static final String MODELO = Config.get("a07p.modelo", "claude-sonnet-5");

    public static final String SYSTEM = "Você é o conciliador de notas do Faturei, um SaaS de notas fiscais. "
            + "Para cada nota da lista: busque o evento da SEFAZ com faturei_evento_sefaz, leia o motivo da "
            + "rejeição e diga em uma frase o que fazer. Trabalhe uma nota de cada vez, na ordem em que "
            + "aparecem. Responda em português.";

    private record Rejeicao(String codigo, String motivo, String conserto) {}

    public record Nota(String numero, String clienteId, double valor, String codigo, String motivo) {}

    private static final List<Rejeicao> REJEICOES = List.of(
            new Rejeicao("509", "IE do destinatário não cadastrada na UF", "corrigir a inscrição estadual no cadastro do cliente e reemitir"),
            new Rejeicao("539", "duplicidade de NF-e com diferença na chave de acesso", "consultar a chave já autorizada e cancelar a duplicada"),
            new Rejeicao("204", "duplicidade de NF-e", "usar a nota já autorizada; não reemitir"),
            new Rejeicao("610", "CFOP incompatível com a UF do destinatário", "trocar o CFOP de 5102 para 6102 e reemitir"),
            new Rejeicao("778", "NCM informado não existe na tabela vigente", "atualizar o NCM do item pela tabela do mês e reemitir"));

    /** As 20 notas rejeitadas da noite. O número é o que o agente recebe; o resto sai da tool. */
    public static final List<Nota> NOTAS = IntStream.range(0, 20)
            .mapToObj(i -> new Nota(String.valueOf(1601 + i), "C-" + (31000 + i % 7), 480 + i * 137.5,
                    REJEICOES.get(i % REJEICOES.size()).codigo(), REJEICOES.get(i % REJEICOES.size()).motivo()))
            .toList();

    private static final ObjectMapper JSON = new ObjectMapper();

    private Faturei() {}

    /** As primeiras n notas da noite. */
    public static List<Nota> notas(int n) {
        return NOTAS.subList(0, Math.min(n, NOTAS.size()));
    }

    /**
     * O evento da SEFAZ é o que incha o contexto: XML verboso, lido uma vez e nunca mais.
     * {@code tamanho} multiplica o corpo (o número de itens da nota) para a curva ficar visível
     * sem precisar de 200 notas. O passo 3 usa um tamanho bem maior, porque o contexto precisa
     * passar dos 50 mil tokens que a compactação exige.
     */
    public static String eventoSefaz(String numero, int tamanho) {
        Nota nota = NOTAS.stream().filter(n -> n.numero().equals(numero)).findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Nota " + numero + " não está na lista da noite. Os números vão de 1601 a 1620."));
        String chave = "35261012345678000190550010000" + numero + "1" + numero + "9876543";
        // Um evento de verdade tem protocolo, assinatura e o XML da nota. Aqui o "XML" é repetido
        // `tamanho` vezes: o que importa para a aula é o tamanho em tokens, não o conteúdo fiscal.
        String itens = IntStream.range(0, tamanho).mapToObj(k -> String.format(Locale.ROOT,
                "    <det nItem=\"%d\"><prod><cProd>SKU-%d</cProd><xProd>Item de teste %d do lote de conciliacao</xProd>"
                        + "<NCM>84713012</NCM><CFOP>5102</CFOP><uCom>UN</uCom><qCom>1.0000</qCom><vUnCom>%.4f</vUnCom></prod>"
                        + "<imposto><ICMS><ICMS00><orig>0</orig><CST>00</CST><vBC>%.2f</vBC><pICMS>18.00</pICMS></ICMS00></ICMS></imposto></det>",
                k + 1, k + 1000, k + 1, nota.valor() / tamanho, nota.valor())).collect(Collectors.joining("\n"));
        return String.join("\n",
                "<retEnviNFe versao=\"4.00\">",
                "  <chNFe>" + chave + "</chNFe>",
                "  <cStat>" + nota.codigo() + "</cStat>",
                "  <xMotivo>Rejeicao: " + nota.motivo() + "</xMotivo>",
                "  <dhRecbto>2026-11-04T03:" + (10 + Integer.parseInt(numero) % 45) + ":00-03:00</dhRecbto>",
                "  <nfeProc>",
                itens,
                "  </nfeProc>",
                "</retEnviNFe>");
    }

    // Tools da API beta (BetaTool): context_management só existe em client.beta().messages().
    public static final BetaTool EVENTO_SEFAZ = tool(
            "faturei_evento_sefaz",
            "Busca na SEFAZ o evento de retorno de uma nota fiscal rejeitada e devolve o XML cru, com o código de "
                    + "rejeição (cStat), o motivo (xMotivo) e os itens da nota. Use uma vez por nota, quando precisar saber "
                    + "por que ela foi rejeitada. O retorno é longo: leia o motivo e siga, não é preciso reler o evento de "
                    + "notas já tratadas.",
            Map.of("numero", "Número da nota, com 4 dígitos. Ex.: 1601"));

    /**
     * A tabela de regras é o contrário do evento: é curta e serve para todas as voltas.
     * No passo 2 ela entra em {@code exclude_tools}, para a poda nunca apagá-la.
     */
    public static final BetaTool REGRAS_FISCAIS = tool(
            "faturei_regras_fiscais",
            "Devolve a tabela de códigos de rejeição da SEFAZ com o conserto recomendado de cada um. Chame uma única "
                    + "vez, no começo do trabalho: a tabela vale para todas as notas do lote e não muda durante a conciliação.",
            Map.of());

    public static final List<BetaTool> TOOLS = List.of(EVENTO_SEFAZ, REGRAS_FISCAIS);

    private static BetaTool tool(String nome, String descricao, Map<String, String> parametros) {
        var propriedades = BetaTool.InputSchema.Properties.builder();
        parametros.forEach((param, desc) ->
                propriedades.putAdditionalProperty(param, JsonValue.from(Map.of("type", "string", "description", desc))));
        return BetaTool.builder()
                .name(nome)
                .description(descricao)
                .inputSchema(BetaTool.InputSchema.builder()
                        .properties(propriedades.build())
                        .required(List.copyOf(parametros.keySet()))
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                        .build())
                .strict(true)
                .build();
    }

    /** O seu código: o Claude nunca vê isto, só o que volta. Erro é lançado e o loop devolve com is_error. */
    public static String executar(String nome, JsonValue entrada, int tamanho) {
        if (nome.equals(EVENTO_SEFAZ.name())) {
            Map<String, String> i = JSON.convertValue(entrada, new TypeReference<Map<String, String>>() {});
            return eventoSefaz(i.get("numero"), tamanho);
        }
        if (nome.equals(REGRAS_FISCAIS.name())) {
            return REJEICOES.stream()
                    .map(r -> r.codigo() + ": " + r.motivo() + " → " + r.conserto())
                    .collect(Collectors.joining("\n"));
        }
        throw new IllegalStateException("Tool " + nome + " não existe.");
    }
}
