package br.com.ntconsult.claude.labs.a07p;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a07p.Loop.Corrida;
import br.com.ntconsult.claude.labs.a07p.Loop.Volta;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaCompact20260112Edit;
import com.anthropic.models.beta.messages.BetaContextManagementConfig;
import com.anthropic.models.beta.messages.BetaInputTokensTrigger;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Passo 3 — compactar: {@code compact_20260112}.
 *
 * <p>ATENÇÃO AO CUSTO: o gatilho mínimo é 50 mil tokens de entrada, então este passo precisa mesmo
 * encher o contexto. Por isso tem tamanho e número de notas próprios (a07p.compactar-tamanho=90 e
 * a07p.compactar-notas=9). Nessa configuração a corrida gasta uns 350 mil tokens de entrada, perto de
 * US$ 0,50.
 *
 * <p>config.properties: a07p.gatilho (padrão 50000), a07p.instrucoes=true (resumo com prompt próprio e a
 * ordem de não chamar tools) e a07p.pausar=true (a API para logo depois do resumo).
 */
public class Compactar {

    private static final String BETA = "compact-2026-01-12";

    public static void executar() {
        int n = Integer.parseInt(Config.get("a07p.compactar-notas", "9"));
        int tamanho = Integer.parseInt(Config.get("a07p.compactar-tamanho", "90"));
        long gatilho = Long.parseLong(Config.get("a07p.gatilho", "50000")); // o mínimo que a API aceita

        BetaCompact20260112Edit.Builder edit = BetaCompact20260112Edit.builder()
                .trigger(BetaInputTokensTrigger.of(gatilho));
        if (Boolean.parseBoolean(Config.get("a07p.instrucoes", "false"))) {
            // `instructions` SUBSTITUI o prompt padrão de sumarização: não acrescenta nada a ele.
            // A página Compaction avisa: com `tools` definidas, o modelo às vezes chama uma tool em vez
            // de escrever o resumo, e o bloco volta com content: null. Daí a última frase.
            edit.instructions("Resuma a conversa dentro de <summary></summary>. Preserve: quais notas já foram conciliadas "
                    + "e com que conserto, as regras fiscais consultadas e quais notas ainda faltam. Não chame nenhuma tool "
                    + "enquanto escreve este resumo; responda só com texto.");
        }
        if (Boolean.parseBoolean(Config.get("a07p.pausar", "false"))) {
            edit.pauseAfterCompaction(true);
        }

        if (tamanho < 60) {
            System.out.println("aviso: a07p.compactar-tamanho=" + tamanho + " é pequeno para este passo. Com o gatilho em " + gatilho + ",");
            System.out.println("o contexto pode nunca chegar lá e a compactação não dispara. Use 90.\n");
        }

        AnthropicClient client = Claude.client();
        List<Faturei.Nota> notas = Faturei.notas(n);

        Corrida c = Loop.rodar(client, Loop.Opcoes.de(
                        "Concilie estas notas rejeitadas, uma de cada vez: "
                                + notas.stream().map(Faturei.Nota::numero).collect(Collectors.joining(", ")) + ".",
                        tamanho, n + 5)
                .comContextManagement(BetaContextManagementConfig.builder().addEdit(edit.build()).build(), BETA)
                // O breakpoint no fim do system é o que mantém o system em cache quando o resumo chega.
                .comCache()
                .aoAndar(v -> System.out.println(String.format(Locale.ROOT, "volta %2d: contexto %7d", v.n(), v.entrada())
                        + (v.compactou() != null
                                ? "  ← COMPACTOU: leu " + v.compactou().entrada() + " e escreveu " + v.compactou().saida() + " tokens de resumo"
                                : "")
                        + "  · " + v.texto())));

        Loop.tabela(c);

        // O bloco `compaction` chega no começo do content da volta que compactou, e SÓ nela.
        // Da volta seguinte em diante ele vive no histórico, e é de lá que a API o lê. Por isso
        // procuramos nas voltas, e não na última resposta.
        List<Volta> compactadas = c.voltas().stream().filter(Volta::temBloco).toList();
        if (!compactadas.isEmpty()) {
            for (Volta v : compactadas) {
                System.out.println("\n--- bloco compaction da volta " + v.n() + " ---");
                System.out.println(v.resumo() != null
                        ? v.resumo().substring(0, Math.min(900, v.resumo().length()))
                        : "(content: null — a compactação não produziu resumo válido)");
                System.out.println("--- fim ---");
            }
        } else {
            System.out.println("\nnenhum bloco compaction nesta corrida: o contexto não chegou ao gatilho.");
            System.out.println("suba a07p.compactar-tamanho ou a07p.compactar-notas, ou baixe a07p.gatilho (mínimo 50000).");
        }

        long vezes = c.voltas().stream().filter(v -> v.compactou() != null).count();
        System.out.println("\ncompactou " + vezes + " vez(es). O resumo é uma amostragem à parte:");
        System.out.println("ele NÃO está em usage.input_tokens do topo, só em usage.iterations.");
    }
}
