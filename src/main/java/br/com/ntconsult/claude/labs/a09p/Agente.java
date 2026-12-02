package br.com.ntconsult.claude.labs.a09p;

import br.com.ntconsult.claude.commons.Config;
import io.github.markpollack.claude.agent.sdk.ClaudeClient;
import io.github.markpollack.claude.agent.sdk.ClaudeSyncClient;
import io.github.markpollack.claude.agent.sdk.config.PermissionMode;
import io.github.markpollack.claude.agent.sdk.hooks.HookRegistry;
import io.github.markpollack.claude.agent.sdk.mcp.McpServerConfig;
import io.github.markpollack.claude.agent.sdk.transport.CLIOptions;
import io.github.markpollack.claude.agent.sdk.types.Message;
import io.github.markpollack.claude.agent.sdk.types.ResultMessage;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * O agente do Faturei com o Agent SDK: as opções que os quatro passos têm em comum e o {@code for} que
 * substitui o loop da a05p. Lá eram 160 linhas em {@code Loop.java}; aqui o loop é do SDK, e o seu
 * trabalho migra do encanamento para as <b>opções</b>.
 *
 * <p>Atenção ao que este SDK é: ele abre o Claude Code ({@code claude}) como subprocesso e conversa com ele
 * por stream-json. Cada campo de {@link CLIOptions} vira uma flag do CLI ({@code --max-turns},
 * {@code --allowedTools}...). Por isso o {@code claude} precisa estar instalado e no PATH.
 */
public final class Agente {

    public static final String SYSTEM = "Você é o assistente de suporte do Faturei, um SaaS de notas fiscais. "
            + "Responda em português, em poucas frases, com os dados que as tools trouxerem. "
            + "Só cancele uma nota quando o usuário pedir o cancelamento de uma nota específica.";

    private Agente() {}

    /**
     * As opções-base: só as tools do Faturei, nada do disco, nada de conector. Cada passo parte daqui e
     * muda uma coisa.
     */
    public static CLIOptions.Builder base() {
        return base(true);
    }

    /** {@code fecharConectores=false} tira o {@code --strict-mcp-config} (passo 2, a09p.conectores). */
    public static CLIOptions.Builder base(boolean fecharConectores) {
        // O servidor MCP é este mesmo programa, em outro processo: mesmo java, mesmo classpath.
        // (No TypeScript era createSdkMcpServer, em processo; veja o comentário em Servidor.)
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var servidor = new McpServerConfig.McpStdioServerConfig(java,
                List.of("-cp", System.getProperty("java.class.path"), Servidor.class.getName()));

        CLIOptions.Builder opcoes = CLIOptions.builder()
                .model(Faturei.MODELO)
                // A chave do mcpServers vira o prefixo do nome da tool: mcp__faturei__buscar_nota.
                .mcpServer(Faturei.SERVIDOR, servidor)
                // tools: lista vazia tira as embutidas (Read, Bash, WebSearch...) do contexto.
                // allowedTools é outra camada: libera de perguntar. As duas juntas dão um agente que
                // só sabe fazer o que o Faturei expõe.
                .tools(List.of())
                .allowedTools(Faturei.TOOLS)
                // DEFAULT, e não o BYPASS que o SDK Java usa se você não disser nada: com bypass o
                // agente nem pergunta. Aqui só passa o que está em allowedTools.
                .permissionMode(PermissionMode.DEFAULT)
                // Sem settingSources, o agente leria o CLAUDE.md, as skills e os hooks deste repositório.
                // Num agente de produto isso é quase sempre surpresa, não recurso. O SDK Java só manda a
                // flag se a lista não for vazia, então a lista vazia vai por extraArg.
                .extraArg("setting-sources", "")
                // O SDK só repassa ao subprocesso uma lista curta de variáveis do ambiente. A chave vem
                // do config.properties, como nos outros labs, e assim o claude não cai no login.
                .env("ANTHROPIC_API_KEY", Config.required("anthropic.api-key"))
                .timeout(Duration.ofMinutes(5));
        if (fecharConectores) {
            // Sem isto, os conectores MCP do claude.ai entram na mesa mesmo com tools vazio e
            // settingSources vazio, se a sessão se autentica com o login do claude.ai.
            opcoes.extraArg("strict-mcp-config", null);
        }
        return opcoes;
    }

    /**
     * Roda uma pergunta e imprime as mensagens como elas chegam. É o {@code for await (const m of query(...))}
     * do TypeScript. Devolve a mensagem final (a do custo e do subtype).
     */
    public static ResultMessage rodar(String prompt, CLIOptions opcoes, HookRegistry hooks) {
        ClaudeClient.SyncSpecWithOptions cliente = ClaudeClient.sync(opcoes).workingDirectory(Path.of("").toAbsolutePath());
        if (hooks != null) {
            cliente.hookRegistry(hooks);
        }
        ResultMessage resultado = null;
        try (ClaudeSyncClient sessao = cliente.build()) {
            sessao.connect(prompt);
            // messages() para depois do ResultMessage: é o fim desta pergunta.
            for (Message m : sessao.messages()) {
                Mostrar.mostrar(m);
                if (m instanceof ResultMessage r) {
                    resultado = r;
                }
            }
        }
        return resultado;
    }
}
