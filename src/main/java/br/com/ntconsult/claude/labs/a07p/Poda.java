package br.com.ntconsult.claude.labs.a07p;

import static br.com.ntconsult.claude.labs.a07p.Faturei.MODELO;
import static br.com.ntconsult.claude.labs.a07p.Faturei.REGRAS_FISCAIS;
import static br.com.ntconsult.claude.labs.a07p.Faturei.SYSTEM;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a07p.Loop.Corrida;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaClearToolUses20250919Edit;
import com.anthropic.models.beta.messages.BetaContextManagementConfig;
import com.anthropic.models.beta.messages.BetaInputTokensClearAtLeast;
import com.anthropic.models.beta.messages.BetaInputTokensTrigger;
import com.anthropic.models.beta.messages.BetaToolUsesKeep;
import com.anthropic.models.beta.messages.MessageCountTokensParams;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Passo 2 — podar o tool_result já lido: {@code clear_tool_uses_20250919}. A mesma corrida do passo 1,
 * agora com context_management. Compare as duas tabelas.
 *
 * <p>config.properties, a07p.modo:
 * <ul>
 *   <li>nu: sem poda (igual ao passo 1, para ter o par de comparação)
 *   <li>padrao: só o tipo da estratégia, gatilho 100k e keep 3 (num lab curto, não dispara)
 *   <li>agressivo (padrão): gatilho baixo e keep 1, para a poda disparar num lab curto
 *   <li>protegido: agressivo + exclude_tools, a tabela de regras nunca é apagada
 * </ul>
 */
public class Poda {

    private static final String BETA = "context-management-2025-06-27";

    public static void executar() {
        int n = Integer.parseInt(Config.get("a07p.notas", "8"));
        int tamanho = Integer.parseInt(Config.get("a07p.tamanho", "12"));
        String modo = Config.get("a07p.modo", "agressivo");
        if (!List.of("nu", "padrao", "agressivo", "protegido").contains(modo)) {
            System.out.println("a07p.modo desconhecido: " + modo + ". Use nu, padrao, agressivo ou protegido.");
            return;
        }
        BetaContextManagementConfig cm = configuracao(modo);

        AnthropicClient client = Claude.client();
        List<Faturei.Nota> notas = Faturei.notas(n);
        String pergunta = "Antes de começar, consulte a tabela de regras fiscais uma vez. Depois concilie estas notas "
                + "rejeitadas, uma de cada vez: " + notas.stream().map(Faturei.Nota::numero).collect(Collectors.joining(", ")) + ".";

        System.out.println("modo: " + modo + (cm == null ? " (sem context_management)" : ""));

        // count_tokens aceita context_management e mostra a conta JÁ editada, de graça. No pedido inicial
        // ainda não há tool_result para podar: o número é o tamanho de partida, o mesmo da volta 1.
        // Para ver a poda nele, mande um histórico que já passou do gatilho.
        if (cm != null) {
            MessageCountTokensParams.Builder previa = MessageCountTokensParams.builder()
                    .model(MODELO)
                    .system(SYSTEM)
                    .addUserMessage(pergunta)
                    .contextManagement(cm)
                    .addBeta(BETA);
            Faturei.TOOLS.forEach(previa::addTool);
            System.out.println("count_tokens com a poda ligada: " + client.beta().messages().countTokens(previa.build()).inputTokens()
                    + " tokens no pedido inicial (nada para podar ainda)\n");
        }

        Corrida c = Loop.rodar(client, Loop.Opcoes.de(pergunta, tamanho, n + 5)
                .comContextManagement(cm, BETA)
                .comCache()
                .aoAndar(v -> System.out.println(String.format(Locale.ROOT, "volta %2d: contexto %7d", v.n(), v.entrada())
                        + (v.editado() != null ? "  ← apagou " + v.editado().chamadas() + " chamadas, " + v.editado().tokens() + " tokens" : "")
                        + "  · " + v.texto())));

        Loop.tabela(c);

        long podas = c.voltas().stream().filter(v -> v.editado() != null).count();
        System.out.println("\na poda entrou em " + podas + " das " + c.voltas().size() + " voltas.");
        System.out.println(String.format(Locale.ROOT, "para comparar com o passo 1: a07p.modo=nu (US$ %.3f nesta corrida)", Loop.custo(c)));
        System.out.println("\nrepare que o SEU histórico de mensagens continua inteiro: a edição é no servidor.");
    }

    private static BetaContextManagementConfig configuracao(String modo) {
        return switch (modo) {
            case "nu" -> null;
            case "padrao" -> BetaContextManagementConfig.builder()
                    .addEdit(BetaClearToolUses20250919Edit.builder().build())
                    .build();
            case "agressivo" -> BetaContextManagementConfig.builder().addEdit(agressivo().build()).build();
            // A tabela de regras é consultada uma vez e vale para todas as notas: nunca apagar.
            default -> BetaContextManagementConfig.builder()
                    .addEdit(agressivo().addExcludeTool(REGRAS_FISCAIS.name()).build())
                    .build();
        };
    }

    private static BetaClearToolUses20250919Edit.Builder agressivo() {
        return BetaClearToolUses20250919Edit.builder()
                .trigger(BetaInputTokensTrigger.of(8000))
                .keep(BetaToolUsesKeep.of(1))
                // Sem isto, a API poda de pouquinho em pouquinho e quebra o cache toda volta.
                .clearAtLeast(BetaInputTokensClearAtLeast.of(2000));
    }
}
