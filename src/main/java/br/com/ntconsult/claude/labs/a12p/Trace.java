package br.com.ntconsult.claude.labs.a12p;

import static br.com.ntconsult.claude.labs.a12p.Faturei.CANCELAR_NOTA;
import static br.com.ntconsult.claude.labs.a12p.Faturei.CONSULTAR_NOTA;
import static br.com.ntconsult.claude.labs.a12p.Faturei.MODELO;
import static br.com.ntconsult.claude.labs.a12p.Faturei.NOTA_LIMPA;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.ObjectMappers;
import com.anthropic.core.http.HttpResponseFor;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.ErrorType;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.ToolChoice;
import com.anthropic.models.messages.ToolChoiceTool;
import com.anthropic.models.messages.ToolUseBlock;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Passo 4 — quebrar de propósito e ler a trace até a origem.
 *
 * <p>Quatro falhas provocadas, uma em cada linha da camada 5. Para cada uma, o que interessa não é a mensagem:
 * é em QUAL FAIXA ela nasceu, e o que se faz com isso. Nenhuma delas é hipotética — todas saem de uma linha
 * mudada num código que funcionava.
 */
public class Trace {

    public static void executar() throws Exception {
        AnthropicClient claude = Claude.client();

        // ---------------------------------------------------------------------------
        // 1 · 401 — a integração. Chave errada de propósito: nunca chega ao modelo.
        // ---------------------------------------------------------------------------
        cabecalho(1, "401 com uma chave inválida", "a integração");
        try {
            // De propósito SEM o formato de uma chave de verdade: o 401 vem de qualquer jeito, e uma string com
            // cara de chave num arquivo versionado acorda varredor de segredo à toa.
            var builder = AnthropicOkHttpClient.builder().apiKey("chave-invalida-de-proposito-para-o-lab");
            Config.get("anthropic.base-url").ifPresent(builder::baseUrl);
            builder.build().messages().create(MessageCreateParams.builder()
                    .model(Model.of(MODELO)).maxTokens(16).addUserMessage("oi").build());
            System.out.println("   (não falhou — confira a chave e o endereço de config.properties)");
        } catch (AnthropicException e) {
            lerErro(e);
        }
        System.out.println("   o que fazer: não repetir. Chave malformada, revogada ou EXPIRADA.\n");

        // ---------------------------------------------------------------------------
        // 2 · 404 — ainda a integração, e o caso que a aula 11 deixou preparado.
        // ---------------------------------------------------------------------------
        cabecalho(2, "404 pedindo um modelo que não existe mais", "a integração");
        try {
            claude.messages().create(MessageCreateParams.builder()
                    .model(Model.of("claude-3-sonnet-20240229")).maxTokens(16).addUserMessage("oi").build());
            System.out.println("   (não falhou — este modelo ainda responde)");
        } catch (AnthropicException e) {
            lerErro(e);
        }
        System.out.println("   o que fazer: ler a página de depreciações. Depreciado ainda atende; aposentado dá isto.\n");

        // ---------------------------------------------------------------------------
        // 3 · 400 — o SEU código. O tool_use sem o tool_result correspondente.
        // ---------------------------------------------------------------------------
        cabecalho(3, "400 devolvendo o loop de tool use pela metade", "o seu código");
        try {
            claude.messages().create(MessageCreateParams.builder()
                    .model(Model.of(MODELO))
                    .maxTokens(200)
                    .addTool(CONSULTAR_NOTA)
                    .addTool(CANCELAR_NOTA)
                    .addUserMessage("Por que a nota nf-1051 foi rejeitada?")
                    .addAssistantMessageOfBlockParams(List.of(Faturei.chamadaDoAssistente("toolu_lab_a12p_0002", "nf-1051")))
                    // O erro está aqui: o texto veio ANTES do tool_result, em vez de depois.
                    .addUserMessageOfBlockParams(List.of(
                            ContentBlockParam.ofText("Segue o que o sistema devolveu:"),
                            Faturei.resultadoDaTool("toolu_lab_a12p_0002", Faturei.resultadoJson(NOTA_LIMPA))))
                    .build());
            System.out.println("   (não falhou — a ordem dos blocos passou)");
        } catch (AnthropicException e) {
            lerErro(e);
        }
        System.out.println("   o que fazer: um tool_result para cada tool_use, e todos ANTES de qualquer texto.\n");

        // ---------------------------------------------------------------------------
        // 4 · A saída do modelo. Não há erro nenhum: a resposta é que está cortada.
        // ---------------------------------------------------------------------------
        cabecalho(4, "HTTP 200, stop_reason max_tokens, tool_use incompleto", "a saída do modelo");
        HttpResponseFor<Message> bruta = claude.messages().withRawResponse().create(MessageCreateParams.builder()
                .model(Model.of(MODELO))
                .maxTokens(8) // apertado de propósito: não cabe a chamada de ferramenta inteira
                .addTool(CONSULTAR_NOTA)
                .addTool(CANCELAR_NOTA)
                .toolChoice(ToolChoice.ofTool(ToolChoiceTool.builder().name(CONSULTAR_NOTA.name()).build()))
                .addUserMessage("Consulte a nota nf-1051, por favor.")
                .build());
        Message curta = bruta.parse();

        System.out.println("   status: " + bruta.statusCode() + " · sem exceção · request_id: " + requestId(bruta.headers().values("request-id")));
        System.out.println("   stop_reason: " + curta.stopReason().map(StopReason::asString).orElse("null"));
        System.out.println("   blocos: " + (curta.content().isEmpty() ? "nenhum"
                : curta.content().stream().map(Trace::tipo).collect(Collectors.joining(", "))));
        String entrada = curta.content().stream()
                .flatMap(b -> b.toolUse().stream())
                .findFirst()
                .map(Trace::entradaDa)
                .orElse("—");
        System.out.println("   input da ferramenta: " + entrada);
        System.out.println("   usage: " + curta.usage().inputTokens() + " in / " + curta.usage().outputTokens() + " out");
        System.out.println("   o que fazer: tratar como truncada. Bloco tool_use cortado não se conserta no");
        System.out.println("   parse — refaz com max_tokens maior.\n");

        System.out.println("O hábito que fica: ler stop_reason ANTES de usar a resposta, e carregar o");
        System.out.println("request_id para o chamado de suporte. Os três primeiros casos gritam; o quarto");
        System.out.println("devolve 200 e um objeto que parece bom. É esse que chega à produção.");
    }

    private static void cabecalho(int n, String titulo, String faixa) {
        System.out.println("── " + n + " · " + titulo);
        System.out.println("   faixa esperada: " + faixa);
    }

    /** Lê o que importa de um erro do SDK: o tipo, o status, o request_id — e nada além. */
    private static void lerErro(AnthropicException e) {
        if (e instanceof AnthropicServiceException erro) {
            System.out.println("   classe do SDK: " + erro.getClass().getSimpleName() + " · status: " + erro.statusCode());
            System.out.println("   tipo: " + erro.errorType().map(ErrorType::asString).orElse("—"));
            System.out.println("   mensagem: " + corpoDoErro(erro));
            System.out.println("   request_id: " + requestId(erro.headers().values("request-id")));
            List<String> retry = erro.headers().values("retry-after");
            System.out.println("   retry-after: " + (retry.isEmpty() ? "— (ausente)" : retry.get(0)));
            return;
        }
        String m = String.valueOf(e);
        System.out.println("   erro fora da API: " + m.substring(0, Math.min(220, m.length())));
    }

    /** O objeto "error" do corpo ({"type": ..., "message": ...}), sem o envelope em volta. */
    private static String corpoDoErro(AnthropicServiceException erro) {
        try {
            JsonNode corpo = ObjectMappers.jsonMapper().readTree(ObjectMappers.jsonMapper().writeValueAsString(erro.body()));
            String texto = corpo.has("error") ? corpo.get("error").toString() : corpo.toString();
            return texto.substring(0, Math.min(220, texto.length()));
        } catch (Exception ex) {
            return String.valueOf(erro.getMessage());
        }
    }

    private static String requestId(List<String> valores) {
        return valores.isEmpty() ? "— (a requisição nem chegou a ser identificada)" : valores.get(0);
    }

    private static String entradaDa(ToolUseBlock bloco) {
        try {
            return ObjectMappers.jsonMapper().writeValueAsString(bloco._input());
        } catch (Exception e) {
            return String.valueOf(bloco._input());
        }
    }

    private static String tipo(ContentBlock bloco) {
        if (bloco.isText()) return "text";
        if (bloco.isThinking()) return "thinking";
        if (bloco.isToolUse()) return "tool_use";
        return "outro";
    }
}
