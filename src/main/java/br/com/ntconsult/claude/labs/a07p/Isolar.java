package br.com.ntconsult.claude.labs.a07p;

import static br.com.ntconsult.claude.labs.a07p.Faturei.EVENTO_SEFAZ;
import static br.com.ntconsult.claude.labs.a07p.Faturei.MODELO;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a07p.Loop.Corrida;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Passo 4 — isolar: o subagente escrito na mão, sem framework nenhum.
 *
 * <p>A ideia é a da camada 5: o trabalho sujo acontece numa conversa SEPARADA, que morre no fim, e para a
 * conversa principal volta só o resumo. Aqui, "subagente" é literalmente uma segunda lista de mensagens:
 * não é o subagente do Claude Code, nem o Agent SDK (isso é a aula 9). A economia é a mesma, e dá para
 * medir dos dois lados.
 *
 * <p>config.properties: a07p.notas (padrão 8), a07p.tamanho (padrão 12) e a07p.pular-comparacao=true
 * (só a parte isolada, mais barato).
 */
public class Isolar {

    private static final String SYSTEM_SUB = "Você analisa UMA nota fiscal rejeitada. Busque o evento da SEFAZ dessa nota e "
            + "responda em UMA linha, neste formato: \"<numero>: <motivo curto> → <conserto>\". Nada além dessa linha.";

    private record Laudo(String linha, long entrada, long saida) {}

    public static void executar() {
        int n = Integer.parseInt(Config.get("a07p.notas", "8"));
        int tamanho = Integer.parseInt(Config.get("a07p.tamanho", "12"));
        AnthropicClient client = Claude.client();
        List<Faturei.Nota> notas = Faturei.notas(n);

        System.out.println("── com isolamento: " + n + " subagentes, um por nota ──");
        // Em paralelo: são leituras independentes, como as tools paralelas da aula 5.
        // parallelStream + toList() mantém a ordem das notas.
        List<Laudo> laudos = notas.parallelStream().map(nota -> analisar(client, nota.numero(), tamanho)).toList();
        long entradaSub = laudos.stream().mapToLong(Laudo::entrada).sum();
        long saidaSub = laudos.stream().mapToLong(Laudo::saida).sum();
        for (Laudo l : laudos) {
            String linha = l.linha().replaceAll("\\s+", " ");
            System.out.println("  " + linha.substring(0, Math.min(100, linha.length())));
        }

        // Agora o principal, que nunca viu um XML da SEFAZ: ele recebe só as linhas.
        BetaMessage principal = client.beta().messages().create(MessageCreateParams.builder()
                .model(MODELO)
                .maxTokens(2000)
                .system("Você coordena a conciliação noturna do Faturei. Recebeu o laudo de cada nota. Agrupe as notas por "
                        + "tipo de conserto e diga, em até 5 linhas, o que a equipe deve fazer amanhã de manhã.")
                .addUserMessage(laudos.stream().map(Laudo::linha).collect(Collectors.joining("\n")))
                .build());

        System.out.println("\n--- resposta do principal ---");
        System.out.println(principal.content().stream().flatMap(b -> b.text().stream()).map(t -> t.text()).collect(Collectors.joining()));

        long contextoPrincipal = principal.usage().inputTokens();
        long entradaIsolado = entradaSub + contextoPrincipal;
        long saidaIsolado = saidaSub + principal.usage().outputTokens();
        System.out.println("\ncontexto do principal: " + contextoPrincipal + " tokens (nenhum XML entrou aqui)");
        System.out.println("cobrado no total:      " + entradaIsolado + " de entrada + " + saidaIsolado + " de saída");

        // E a mesma conta num agente só, para comparar.
        if (Boolean.parseBoolean(Config.get("a07p.pular-comparacao", "false"))) {
            System.out.println("\n(comparação pulada)");
            return;
        }
        System.out.println("\n── sem isolamento: um agente só, as " + n + " notas na mesma conversa ──");
        Corrida c = Loop.rodar(client, Loop.Opcoes.de(
                "Concilie estas notas rejeitadas, uma de cada vez: "
                        + notas.stream().map(Faturei.Nota::numero).collect(Collectors.joining(", "))
                        + ". No fim, agrupe por tipo de conserto e diga o que a equipe deve fazer amanhã.",
                tamanho, n + 4));
        System.out.println("contexto na última volta: " + c.contextoFinal() + " tokens");
        System.out.println("cobrado no total:         " + c.entradaTotal() + " de entrada + " + c.saidaTotal() + " de saída");

        System.out.println("\n── o que mudou ──");
        System.out.println("contexto do turno final:  " + c.contextoFinal() + " → " + contextoPrincipal + " tokens");
        System.out.println("entrada cobrada no total: " + c.entradaTotal() + " → " + entradaIsolado + " tokens");
        System.out.println(String.format(Locale.ROOT, "\no contexto do principal caiu %.0f×; a entrada cobrada, %.1f×.",
                (double) c.contextoFinal() / contextoPrincipal, (double) c.entradaTotal() / entradaIsolado));
        System.out.println("a entrada cai menos que o contexto porque cada subagente paga a própria definição de tool");
        System.out.println("e o próprio system. Aqui ela ainda caiu, porque sem isolamento cada volta reenvia todos os");
        System.out.println("XMLs anteriores; com poucas notas, ou subagentes com system grande, ela pode empatar ou subir.");
    }

    /** O subagente: uma conversa inteira que começa vazia, faz o trabalho e devolve uma linha. */
    private static Laudo analisar(AnthropicClient client, String numero, int tamanho) {
        List<BetaMessageParam> historico = new ArrayList<>();
        historico.add(BetaMessageParam.builder().role(BetaMessageParam.Role.USER).content("Nota " + numero + ".").build());
        long entrada = 0;
        long saida = 0;

        BetaMessage r = client.beta().messages().create(pedido(historico));
        for (int i = 0; i < 4; i++) {
            entrada += r.usage().inputTokens();
            saida += r.usage().outputTokens();
            if (!r.stopReason().map(s -> s.asString().equals("tool_use")).orElse(false)) {
                break;
            }
            historico.add(r.toParam());
            List<BetaContentBlockParam> resultados = r.content().stream().flatMap(b -> b.toolUse().stream())
                    .map((BetaToolUseBlock b) -> BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder()
                            .toolUseId(b.id())
                            .content(Faturei.executar(b.name(), b._input(), tamanho))
                            .build()))
                    .toList();
            historico.add(BetaMessageParam.builder().role(BetaMessageParam.Role.USER).contentOfBetaContentBlockParams(resultados).build());
            r = client.beta().messages().create(pedido(historico));
        }

        String linha = r.content().stream().flatMap(b -> b.text().stream()).map(t -> t.text()).collect(Collectors.joining(" ")).strip();
        // A janela do subagente morre aqui. Só esta string atravessa.
        return new Laudo(linha, entrada, saida);
    }

    private static MessageCreateParams pedido(List<BetaMessageParam> historico) {
        return MessageCreateParams.builder()
                .model(MODELO)
                .maxTokens(1000)
                .system(SYSTEM_SUB)
                .addTool(EVENTO_SEFAZ)
                .messages(historico)
                .build();
    }
}
