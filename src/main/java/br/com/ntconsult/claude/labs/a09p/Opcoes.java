package br.com.ntconsult.claude.labs.a09p;

import br.com.ntconsult.claude.commons.Config;
import io.github.markpollack.claude.agent.sdk.exceptions.ClaudeSDKException;
import io.github.markpollack.claude.agent.sdk.transport.CLIOptions;

/**
 * Passo 2 — o agente é o objeto de opções (camada 3 do desenho). Cada chave do config.properties mexe num
 * campo e a saída muda. Rode duas vezes seguidas trocando uma coisa só.
 *
 * <ul>
 *   <li>a09p.system = nada | nosso (padrão) | preset: quem escreve o system prompt
 *   <li>a09p.embutidas = true: deixa as tools do Claude Code na mesa
 *   <li>a09p.disco = true: lê CLAUDE.md, skills e hooks do repositório
 *   <li>a09p.teto = 2: maxTurns baixo, para ver o error_max_turns
 *   <li>a09p.orcamento = 0.01: maxBudgetUsd baixo, para ver o error_max_budget_usd
 *   <li>a09p.conectores = true: deixa entrar os conectores MCP do claude.ai (veja o README)
 * </ul>
 */
public class Opcoes {

    public static void executar() {
        String system = Config.get("a09p.system", "nosso");
        boolean embutidas = bool("a09p.embutidas");
        boolean disco = bool("a09p.disco");
        boolean conectores = bool("a09p.conectores");
        int teto = Integer.parseInt(Config.get("a09p.teto", "6"));
        Double orcamento = Config.get("a09p.orcamento").map(Double::valueOf).orElse(null);

        // conectores=true tira o --strict-mcp-config, a flag que fecha a porta dos conectores do claude.ai.
        CLIOptions.Builder opcoes = Agente.base(!conectores).maxTurns(teto);

        // System prompt. Aqui o SDK Java tem uma diferença em relação ao TypeScript, e ela muda o
        // significado do "nada": no TS, sem o campo o SDK manda um prompt MÍNIMO (só chamada de tool, sem as
        // instruções de segurança nem o contexto de ambiente). O CLI sem --system-prompt usa o prompt
        // COMPLETO do Claude Code, que no TS é o preset. Então:
        //   nada   → --system-prompt "" (o prompt mínimo, como o do TypeScript)
        //   nosso  → o prompt do Faturei
        //   preset → não manda a flag (o do Claude Code) e acrescenta uma linha nossa
        switch (system) {
            case "nada" -> opcoes.systemPrompt("");
            case "nosso" -> opcoes.systemPrompt("Você é o assistente de suporte do Faturei, um SaaS de notas fiscais. "
                    + "Responda em português, em poucas frases, com os dados que as tools trouxerem.");
            case "preset" -> opcoes.appendSystemPrompt("Você atende o suporte do Faturei. Responda em português.");
            default -> {
                System.out.println("a09p.system desconhecido: " + system + ". Use nada, nosso ou preset.");
                return;
            }
        }

        // Com embutidas, as tools do Claude Code voltam. Repare no init: a lista cresce, e o agente passa a
        // poder ler arquivo e rodar shell. (null = não manda --tools, e valem as do CLI.)
        if (embutidas) {
            opcoes.tools(null);
        }

        // Com disco, o agente enxerga o CLAUDE.md deste repositório. Sem, só tem o que está no código.
        // (Vai por extraArg, e não por settingSources(), porque a base já manda --setting-sources "" assim
        // e o SDK repetiria a flag.)
        if (disco) {
            opcoes.extraArg("setting-sources", "user,project,local");
        }

        if (orcamento != null) {
            opcoes.maxBudgetUsd(orcamento);
        }

        System.out.println("system=" + system + " · embutidas=" + sn(embutidas) + " · disco=" + sn(disco)
                + " · conectores=" + sn(conectores) + " · maxTurns=" + teto
                + (orcamento != null ? " · maxBudgetUsd=" + orcamento : "") + "\n");

        // A pergunta pede duas tools em sequência; com teto=2 ela não cabe, de propósito.
        try {
            Agente.rodar("Por que a nota 1043 foi rejeitada, e em que plano está o cliente dela?", opcoes.build(), null);
        } catch (ClaudeSDKException e) {
            // O result de erro já foi impresso acima. Sem este catch, o processo morreria com stack trace.
            System.out.println("\n(a chamada terminou em erro: " + e.getMessage() + ")");
        }
    }

    private static boolean bool(String chave) {
        return Boolean.parseBoolean(Config.get(chave, "false"));
    }

    private static String sn(boolean b) {
        return b ? "sim" : "não";
    }
}
