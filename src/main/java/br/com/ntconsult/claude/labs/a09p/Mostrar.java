package br.com.ntconsult.claude.labs.a09p;

import io.github.markpollack.claude.agent.sdk.types.AssistantMessage;
import io.github.markpollack.claude.agent.sdk.types.ContentBlock;
import io.github.markpollack.claude.agent.sdk.types.Message;
import io.github.markpollack.claude.agent.sdk.types.ResultMessage;
import io.github.markpollack.claude.agent.sdk.types.SystemMessage;
import io.github.markpollack.claude.agent.sdk.types.TextBlock;
import io.github.markpollack.claude.agent.sdk.types.ThinkingBlock;
import io.github.markpollack.claude.agent.sdk.types.ToolResultBlock;
import io.github.markpollack.claude.agent.sdk.types.ToolUseBlock;
import io.github.markpollack.claude.agent.sdk.types.UserMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * O fluxo de mensagens da camada 2 do desenho, impresso como ele chega. Sem filtro, sai muito mais
 * coisa (estado interno, eventos de observabilidade): útil para depurar e barulhento para acompanhar.
 */
public final class Mostrar {

    private static final ObjectMapper JSON = new ObjectMapper();

    private Mostrar() {}

    public static void mostrar(Message m) {
        if (m instanceof SystemMessage s && "init".equals(s.subtype())) {
            Map<String, Object> d = s.data();
            String sessao = String.valueOf(d.get("session_id"));
            System.out.println("── init · sessão " + sessao.substring(0, Math.min(8, sessao.length())) + " · modelo " + d.get("model"));
            if (d.get("tools") instanceof List<?> tools) {
                System.out.println("   tools na mesa (" + tools.size() + "): "
                        + tools.stream().map(String::valueOf).collect(Collectors.joining(", ")));
            }
        } else if (m instanceof SystemMessage s && "compact_boundary".equals(s.subtype())) {
            System.out.println("── compactou sozinho (aula 7)");
        } else if (m instanceof AssistantMessage a) {
            for (ContentBlock b : a.content()) {
                if (b instanceof TextBlock t && !t.text().isBlank()) {
                    System.out.println("   texto: " + t.text().strip());
                } else if (b instanceof ThinkingBlock) {
                    System.out.println("   [thinking]");
                } else if (b instanceof ToolUseBlock t) {
                    System.out.println("   tool_use: " + t.name() + " " + json(t.input()));
                }
            }
        } else if (m instanceof UserMessage u && u.getContentAsBlocks() != null) {
            for (ContentBlock b : u.getContentAsBlocks()) {
                if (b instanceof ToolResultBlock r) {
                    String t = texto(r);
                    System.out.println("   → tool_result" + (Boolean.TRUE.equals(r.isError()) ? " (is_error)" : "") + ": "
                            + t.substring(0, Math.min(220, t.length())));
                }
            }
        } else if (m instanceof ResultMessage r) {
            double custo = r.totalCostUsd() != null ? r.totalCostUsd() : 0;
            System.out.println(String.format(Locale.ROOT, "\n── result · subtype: %s · %d voltas · US$ %.4f · %.1fs",
                    r.subtype(), r.numTurns(), custo, r.durationMs() / 1000.0));
            // O campo `result` só existe no success: por isso o subtype vem antes na condição.
            if ("success".equals(r.subtype())) {
                System.out.println("   resposta: " + r.result());
            } else {
                System.out.println("   não terminou a tarefa: não há campo `result` neste subtype.");
            }
        }
    }

    /** O content de um tool_result é string ou lista de blocos; o servidor do Faturei devolve um bloco de texto. */
    private static String texto(ToolResultBlock r) {
        if (r.getContentAsString() != null) {
            return r.getContentAsString();
        }
        if (r.getContentAsList() != null) {
            return r.getContentAsList().stream()
                    .map(p -> "text".equals(p.get("type")) ? String.valueOf(p.get("text")) : "[" + p.get("type") + "]")
                    .collect(Collectors.joining(" "));
        }
        return "";
    }

    private static String json(Object o) {
        try {
            return JSON.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            return String.valueOf(o);
        }
    }
}
