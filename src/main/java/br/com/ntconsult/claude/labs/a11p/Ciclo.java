package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Claude;
import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.models.ModelInfo;
import com.anthropic.models.models.ModelListParams;

/**
 * Passo 4 — o ciclo de vida, perguntado para a API em vez de lembrado de cabeça.
 *
 * <p>A Models API diz o que está disponível para a SUA conta agora. Serve para duas perguntas que ninguém
 * deveria responder por memória: "o id que a gente pinou ainda existe?" e "quais são as opções de substituto?".
 */
public class Ciclo {

    public static void executar() {
        AnthropicClient client = Claude.client();

        System.out.println("══ o que a conta enxerga hoje (mais recente primeiro)\n");
        for (ModelInfo m : client.models().list(ModelListParams.builder().limit(20).build()).data()) {
            String marca = m.id().equals(Faturei.MODELO_PINADO) ? " ← pinado em modelo.json" : "";
            System.out.printf("   %-30s %s%s%n", m.id(), m.displayName(), marca);
        }

        System.out.println("\n══ o id pinado, perguntado direto\n");
        try {
            ModelInfo m = client.models().retrieve(Faturei.MODELO_PINADO);
            System.out.println("   " + m.id() + " · " + m.displayName() + " · criado em " + m.createdAt().toString().substring(0, 10));
        } catch (AnthropicServiceException e) {
            System.out.println("   " + Faturei.MODELO_PINADO + " → " + e.statusCode() + ": " + curto(e, 120));
        }

        // O alias. Ele não aparece na listagem acima — só o snapshot. Aqui a gente pergunta por ele direto,
        // para ver o que o atalho resolve. É de graça.
        String alias = "claude-haiku-4-5";
        System.out.println("\n══ o alias (" + alias + "), que não aparece na listagem\n");
        try {
            ModelInfo m = client.models().retrieve(alias);
            System.out.println("   models.retrieve('" + alias + "') → " + m.id() + " · " + m.displayName());
            System.out.println("   " + (m.id().equals(alias) ? "devolveu o próprio alias" : "resolveu para o snapshot " + m.id()));
        } catch (AnthropicServiceException e) {
            System.out.println("   models.retrieve('" + alias + "') → " + e.statusCode() + ": " + curto(e, 100));
        }

        // Um id que já foi aposentado, para ver o que acontece DEPOIS da data sem esperar a próxima
        // aposentadoria: o pedido não degrada, ele falha.
        String aposentado = "claude-3-7-sonnet-20250219";
        System.out.println("\n══ um id aposentado (" + aposentado + "), para ver a falha de verdade\n");
        try {
            ModelInfo m = client.models().retrieve(aposentado);
            System.out.println("   ainda listado: " + m.id() + " · " + m.displayName());
        } catch (AnthropicServiceException e) {
            System.out.println("   models.retrieve → " + e.statusCode() + ": " + curto(e, 120));
        }
        try {
            client.messages().create(MessageCreateParams.builder()
                    .model(Model.of(aposentado)).maxTokens(16).addUserMessage("oi").build());
            System.out.println("   messages.create → 200 (o modelo ainda atende)");
        } catch (AnthropicServiceException e) {
            System.out.println("   messages.create  → " + e.statusCode() + ": " + curto(e, 120));
        }

        System.out.println("\nDepreciado ainda atende. Aposentado falha — e é por isso que os dois estados");
        System.out.println("têm nomes diferentes. Para achar quem ainda chama o id velho, o caminho não é");
        System.out.println("esta API: é o Console, em Usage → Export, que devolve CSV por chave e por modelo.");
    }

    private static String curto(AnthropicServiceException e, int max) {
        return Suite.motivo(e, max);
    }
}
