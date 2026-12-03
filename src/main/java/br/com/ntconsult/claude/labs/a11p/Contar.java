package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Claude;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCountTokensParams;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Passo 1 — a mudança que não dá erro nenhum.
 *
 * <p>Contagem de token é GRÁTIS e tem limite de taxa próprio, separado do de criação de mensagem. Ou seja:
 * dá para responder "quanto muda se a gente trocar de modelo?" antes de gastar um centavo — e antes de
 * escrever qualquer código de migração.
 */
public class Contar {

    private static final List<String> MODELOS = List.of("claude-haiku-4-5-20251001", "claude-sonnet-5");

    public static void executar() {
        AnthropicClient client = Claude.client();
        Faturei.Nota nota = Faturei.NOTAS.get(0);
        System.out.println("Prompt (" + Faturei.PROMPT_VERSAO + "): " + Faturei.PROMPT.length() + " caracteres · nota de exemplo: " + nota.id());
        System.out.println("max_tokens configurado: " + Faturei.MAX_TOKENS + " · campos do schema: "
                + String.join(", ", Faturei.camposDoSchema()) + "\n");

        Map<String, Long> contagens = new LinkedHashMap<>();
        for (String modelo : MODELOS) {
            long tokens = client.messages().countTokens(MessageCountTokensParams.builder()
                    .model(modelo)
                    .system(Faturei.PROMPT)
                    .addUserMessage(nota.evento())
                    .build()).inputTokens();
            contagens.put(modelo, tokens);
            System.out.printf("%-28s %d tokens de entrada%n", modelo, tokens);
        }

        long va = contagens.get(MODELOS.get(0));
        long vb = contagens.get(MODELOS.get(1));
        System.out.println(String.format(Locale.ROOT, "%nO MESMO texto: %+d tokens (%.1f%%) ao trocar de modelo.", vb - va, (vb - va) * 100.0 / va));
        System.out.println("Nada quebrou. Mas usage, janela, max_tokens e a fatura são outros.");
        System.out.println("Por isso a documentação manda medir de novo em vez de reaproveitar a contagem antiga.");

        // A conta do mês inteiro, com o volume do requisito da camada 1: 4 mil notas.
        // Repare: o preço por token do Sonnet 5 é o dobro, mas a conta fica ainda maior que o dobro, porque
        // os tokens a mais entram multiplicando. Quem estimou olhando só a tabela de preço errou para menos.
        long volume = 4000;
        Locale pt = Locale.of("pt", "BR");
        for (String modelo : MODELOS) {
            double[] preco = Suite.TABELA.get(modelo);
            long tokens = contagens.get(modelo) * volume;
            System.out.println(String.format(Locale.ROOT, "%-28s %d notas → %s tokens de entrada · US$ %.2f", modelo, volume,
                    String.format(pt, "%,d", tokens), tokens * preco[0] / 1e6));
        }
    }
}
