package br.com.ntconsult.claude.labs.a09p;

/**
 * Passo 1 — a mesma pergunta do passo 1 da aula 5, agora sem loop nenhum escrito por nós. Duas tools em
 * sequência, porque o cliente_id só aparece depois de buscar a nota.
 *
 * <p>Para reparar: a linha do {@code init} com 3 tools, e não 11. Sem {@code strictMcpConfig} e com o login
 * do claude.ai, entram também os conectores MCP da conta (veja o README).
 */
public class Sdk {

    public static void executar() {
        Agente.rodar("Por que a nota 1043 foi rejeitada, e em que plano está o cliente dela?",
                Agente.base()
                        .systemPrompt(Agente.SYSTEM)
                        .maxTurns(6)
                        .build(),
                null);
    }
}
