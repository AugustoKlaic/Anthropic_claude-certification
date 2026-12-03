package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Claude;
import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.ThinkingConfigEnabled;
import java.util.List;
import java.util.function.Function;

/**
 * Passo 2 — as três quebras barulhentas.
 *
 * <p>O mesmo pedido, nos dois modelos. No Haiku 4.5 cada um responde; no Sonnet 5 cada um devolve 400, com a
 * mensagem real da API. Custa quase nada: os 400 não geram token, e as três chamadas que passam são curtas.
 */
public class Quebras {

    private static final List<String> MODELOS = List.of("claude-haiku-4-5-20251001", "claude-sonnet-5");

    private record Caso(String nome, Function<MessageCreateParams.Builder, MessageCreateParams.Builder> ajuste) {}

    private static final List<Caso> CASOS = List.of(
            new Caso("temperature: 0", p -> p.temperature(0.0)),
            new Caso("thinking: {enabled, budget_tokens: 1024}",
                    p -> p.maxTokens(2048).thinking(ThinkingConfigEnabled.builder().budgetTokens(1024).build())),
            // O prefill abre a string do JSON e deixa o modelo continuar dela.
            new Caso("prefill da mensagem do assistant", p -> p.addAssistantMessage("{\"codigo\": \"")));

    public static void executar() {
        AnthropicClient client = Claude.client();
        String evento = Faturei.NOTAS.get(0).evento();

        for (String modelo : MODELOS) {
            System.out.println("\n══ " + modelo);
            for (Caso caso : CASOS) {
                // A mensagem do usuário entra antes do ajuste: o prefill tem de vir depois dela.
                MessageCreateParams.Builder pedido = MessageCreateParams.builder()
                        .model(Model.of(modelo))
                        .maxTokens(200)
                        .system(Faturei.PROMPT)
                        .addUserMessage(evento);
                try {
                    Message r = client.messages().create(caso.ajuste().apply(pedido).build());
                    System.out.printf("   ✓ %-42s → 200 · %d tokens de saída%n", caso.nome(), r.usage().outputTokens());
                    String texto = Suite.textoDe(r).replaceAll("\\s+", " ");
                    if (!texto.isEmpty()) {
                        System.out.println("     " + texto.substring(0, Math.min(90, texto.length())));
                    }
                } catch (AnthropicServiceException e) {
                    System.out.printf("   ✗ %-42s → %d %s%n", caso.nome(), e.statusCode(), Suite.motivo(e, 150));
                }
            }
        }

        System.out.println("\nAs três são barulhentas: o deploy encontra no primeiro pedido.");
        System.out.println("As silenciosas — tokenizer, ordem dos blocos, janela e preço — estão nos passos 1 e 3.");
    }
}
