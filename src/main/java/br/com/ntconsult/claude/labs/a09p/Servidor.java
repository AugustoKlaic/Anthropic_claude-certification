package br.com.ntconsult.claude.labs.a09p;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ToolAnnotations;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * O servidor MCP do Faturei do lab 9, no transporte stdio: quem o inicia é o Claude Code (o subprocesso
 * que o Agent SDK abre), e não a {@code Main} dos labs. Este processo <b>nunca</b> escreve nada seu no
 * stdout, que é o canal do JSON-RPC.
 *
 * <p>No TypeScript isto é o {@code createSdkMcpServer}, um servidor "em processo". No SDK Java usado aqui
 * esse modo existe no papel mas não executa tools (o código do SDK devolve "not yet implemented"), então o
 * servidor sobe como processo à parte, como na a06p. O Claude Code vê exatamente as mesmas tools.
 */
public class Servidor {

    public static void main(String[] args) throws InterruptedException {
        var transporte = new StdioServerTransportProvider(McpJsonDefaults.getMapper());

        McpServer.sync(transporte)
                .serverInfo(Faturei.SERVIDOR, "1.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
                .tools(buscarNota(), buscarCliente(), cancelarNota())
                .build();

        System.err.println("servidor do Faturei (a09p) no ar (stdio)");
        Thread.currentThread().join();
    }

    // Descrição igual à da aula 5: o que faz, quando usar, quando não, o que volta.
    private static SyncToolSpecification buscarNota() {
        return SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("buscar_nota")
                        .description("Busca uma nota fiscal do Faturei pelo número e devolve cliente_id, valor, data de emissão, "
                                + "status (emitida, rejeitada ou cancelada) e, se rejeitada, o motivo. Use quando o usuário citar "
                                + "um número de nota ou perguntar por que uma nota foi rejeitada. Não traz nome, plano nem situação "
                                + "do cliente: para isso, use buscar_cliente com o cliente_id que esta tool devolve. "
                                + "Não invente um número que o usuário não deu.")
                        .inputSchema(schema(Map.of("numero", "Número da nota, com 4 dígitos. Ex.: 1043")))
                        // Só leitura: pode ser chamada junto com outra tool de leitura na mesma volta.
                        .annotations(new ToolAnnotations(null, true, null, null, null, null))
                        .build())
                .callHandler((exchange, pedido) -> resultado(() -> Faturei.buscarNota(arg(pedido.arguments(), "numero"))))
                .build();
    }

    private static SyncToolSpecification buscarCliente() {
        return SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("buscar_cliente")
                        .description("Busca um cliente do Faturei pelo cliente_id e devolve nome, plano (Essencial ou Pro) e "
                                + "situação da conta. Use quando o usuário perguntar pelo plano ou pela situação de um cliente, "
                                + "ou depois de buscar_nota, para saber de quem é a nota. Não lista as notas do cliente.")
                        .inputSchema(schema(Map.of("cliente_id", "Código do cliente no formato C-NNNNN. Ex.: C-31007")))
                        .annotations(new ToolAnnotations(null, true, null, null, null, null))
                        .build())
                .callHandler((exchange, pedido) -> resultado(() -> Faturei.buscarCliente(arg(pedido.arguments(), "cliente_id"))))
                .build();
    }

    private static SyncToolSpecification cancelarNota() {
        Map<String, String> parametros = new LinkedHashMap<>();
        parametros.put("numero", "Número da nota a cancelar, com 4 dígitos.");
        parametros.put("motivo", "O motivo do cancelamento, nas palavras do usuário.");
        return SyncToolSpecification.builder()
                .tool(McpSchema.Tool.builder()
                        .name("cancelar_nota")
                        .description("Cancela uma nota fiscal emitida. É irreversível: a nota cancelada não volta a valer. "
                                + "Use só quando o usuário pedir o cancelamento de uma nota específica, e diga o motivo que ele deu.")
                        .inputSchema(schema(parametros))
                        // destructiveHint é informativo: NÃO impede nada. Quem impede é o hook do passo 3.
                        .annotations(new ToolAnnotations(null, false, true, null, null, null))
                        .build())
                .callHandler((exchange, pedido) -> resultado(() -> Faturei.cancelarNota(
                        arg(pedido.arguments(), "numero"), arg(pedido.arguments(), "motivo"))))
                .build();
    }

    private static String arg(Map<String, Object> argumentos, String nome) {
        return String.valueOf(argumentos.get(nome));
    }

    /**
     * Erro de execução: volta como resultado com isError, e o Claude pode se corrigir. É o isError: true
     * do TypeScript, que deixa VOCÊ escolher a frase que o modelo lê quando a tool falha.
     */
    private static CallToolResult resultado(Supplier<String> fn) {
        try {
            return CallToolResult.builder().addTextContent(fn.get()).build();
        } catch (RuntimeException e) {
            return CallToolResult.builder().addTextContent(e.getMessage()).isError(true).build();
        }
    }

    /** O inputSchema (JSON Schema) de uma tool cujos parâmetros são todos string e obrigatórios. */
    private static Map<String, Object> schema(Map<String, String> parametros) {
        Map<String, Object> propriedades = new LinkedHashMap<>();
        parametros.forEach((nome, descricao) -> propriedades.put(nome, Map.of("type", "string", "description", descricao)));
        return Map.of("type", "object", "properties", propriedades, "required", List.copyOf(parametros.keySet()));
    }
}
