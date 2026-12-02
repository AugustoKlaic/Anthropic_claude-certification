package br.com.ntconsult.claude.labs.a10p;

import br.com.ntconsult.claude.commons.Claude;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.StopReason;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.core.util.Separators;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Passo 1 — a mesma pergunta, pela Messages API pura.
 *
 * <p>O ponto do passo é o payload, não a resposta: leia o que sai em "o pedido inteiro". Não há CLAUDE.md,
 * não há skill, não há arquivo: o modelo só vê o que está nesse JSON. Quem quiser que ele conheça o Faturei
 * tem de colar o Faturei lá dentro.
 */
public class Api {

    static final String PERGUNTA = "Por que a nota 1043 foi rejeitada?";
    static final String SYSTEM = "Você responde sobre notas fiscais do Faturei.";
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Só mostra o pedido. Não gasta nada e não precisa de chave. */
    public static void simular() {
        System.out.println(montar(false).json);
    }

    /** Manda o pedido. {@code comContexto=true} cola o notas.json nele, que é o que o Claude Code faz por você. */
    public static void executar(boolean comContexto) {
        Pedido pedido = montar(comContexto);
        System.out.println(pedido.json);

        AnthropicClient client = Claude.client();
        Message r = client.messages().create(MessageCreateParams.builder()
                .model(Model.of(Cli.MODELO))
                .maxTokens(400)
                .system(SYSTEM)
                .addUserMessage(pedido.conteudo)
                .build());

        System.out.println("\n--- a resposta ---");
        System.out.println(Claude.texto(r));
        System.out.printf("%nusage: %d in / %d out · stop_reason: %s%n", r.usage().inputTokens(), r.usage().outputTokens(),
                r.stopReason().map(StopReason::asString).orElse("null"));
    }

    private record Pedido(String json, String conteudo) {}

    private static Pedido montar(boolean comContexto) {
        String conteudo = PERGUNTA;
        if (comContexto) {
            // <dados> em volta do JSON e a pergunta DEPOIS do dado: a recomendação da documentação para
            // entrada longa (documento no topo, pergunta no fim).
            conteudo = "<dados_faturei>\n" + lerNotas() + "\n</dados_faturei>\n\n" + PERGUNTA;
        }

        // O JSON abaixo é o corpo HTTP que o SDK vai mandar, escrito à mão na mesma ordem, só para você ler.
        ObjectNode corpo = JSON.createObjectNode();
        corpo.put("model", Cli.MODELO);
        corpo.put("max_tokens", 400);
        corpo.put("system", SYSTEM);
        corpo.putArray("messages").addObject().put("role", "user").put("content", conteudo);

        String compacto = corpo.toString();
        // Jackson imprime "chave" : valor e arrays numa linha só; aqui sai no formato que se lê no dia a dia.
        DefaultPrettyPrinter bonito = new DefaultPrettyPrinter()
                .withSeparators(Separators.createDefaultInstance().withObjectFieldValueSpacing(Separators.Spacing.AFTER));
        bonito.indentArraysWith(DefaultIndenter.SYSTEM_LINEFEED_INSTANCE);
        String legivel;
        try {
            legivel = JSON.writer(bonito).writeValueAsString(corpo);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new Pedido("--- o pedido inteiro, como sai daqui ---\n" + legivel + "\n\n(" + compacto.length()
                + " caracteres. Tudo isto foi escrito por você.)", conteudo);
    }

    private static String lerNotas() {
        try {
            return Files.readString(Path.of(Cli.PROJETO, "notas.json"), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new IllegalStateException("Não achei " + Cli.PROJETO + "/notas.json (rode a Main da raiz do projeto).", e);
        }
    }
}
