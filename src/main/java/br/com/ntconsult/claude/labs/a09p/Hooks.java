package br.com.ntconsult.claude.labs.a09p;

import io.github.markpollack.claude.agent.sdk.hooks.HookRegistry;
import io.github.markpollack.claude.agent.sdk.types.control.HookInput;
import io.github.markpollack.claude.agent.sdk.types.control.HookOutput;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/**
 * Passo 3 — a aprovação que a aula 5 fez com um {@code if} dentro do nosso loop agora é um ponto do
 * harness. A regra é a mesma; o que muda é que ela deixa de ser pedido no prompt e passa a ser código que
 * roda sempre.
 *
 * <p>config.properties: a09p.limite (padrão 1000), o valor em reais a partir do qual cancelar é barrado.
 */
public class Hooks {

    private static final Path AUDITORIA = Path.of("auditoria.log");

    public static void executar() {
        HookRegistry hooks = new HookRegistry();
        // O padrão casa com o NOME da tool, e tool de MCP casa pelo nome inteiro (é uma regex).
        hooks.registerPreToolUse(Faturei.CANCELAR_NOTA, Hooks::barrarCancelamentoAlto);
        // Sem padrão: roda em toda chamada de tool. É o que se quer numa auditoria.
        hooks.registerPostToolUse(Hooks::auditar);

        System.out.println("limite de cancelamento: R$ " + Faturei.LIMITE_CANCELAMENTO + " (a09p.limite muda)\n");
        Agente.rodar(
                // Confere as duas notas antes de cancelar: são essas leituras que aparecem no auditoria.log.
                // O cancelamento, barrado pelo hook, não aparece: PostToolUse só roda depois de uma tool que rodou.
                "A nota 1045 saiu em duplicidade com a 1044. Confira as duas e, se forem mesmo iguais, cancele a 1045.",
                Agente.base()
                        .systemPrompt("Você é o assistente de suporte do Faturei, um SaaS de notas fiscais. "
                                + "Responda em português, em poucas frases.")
                        .maxTurns(8)
                        .build(),
                hooks);

        System.out.println("\nauditoria.log tem uma linha por tool executada — inclusive a que foi barrada? Abra e confira.");
    }

    /** PreToolUse: roda ANTES da tool. {@code allow()} deixa passar. */
    private static HookOutput barrarCancelamentoAlto(HookInput input) {
        if (!(input instanceof HookInput.PreToolUseInput pre)) {
            return HookOutput.allow();
        }
        String numero = String.valueOf(pre.toolInput().get("numero"));
        Double valor = Faturei.valorDaNota(numero);

        if (valor != null && valor > Faturei.LIMITE_CANCELAMENTO) {
            System.out.println("   ⛔ hook: nota " + numero + " vale R$ " + valor.intValue() + " — acima do limite de R$ "
                    + Faturei.LIMITE_CANCELAMENTO);
            return HookOutput.builder()
                    // systemMessage é para a pessoa que está olhando o terminal.
                    .systemMessage("Cancelamento da nota " + numero + " barrado pela política do Faturei.")
                    .hookSpecificOutput(HookOutput.HookSpecificOutput.preToolUseDeny(
                            // ESTE texto vai ao Claude como resultado da tool. É o que impede que ele tente
                            // de novo, e o que ele vai parafrasear para o usuário. Escreva para o modelo.
                            "Nota de R$ " + valor.intValue() + ", acima do limite de R$ " + Faturei.LIMITE_CANCELAMENTO
                                    + " para cancelamento automático. Nada foi cancelado. Não tente de novo: "
                                    + "diga ao usuário que o pedido foi encaminhado ao time fiscal."))
                    .build();
        }
        return HookOutput.allow();
    }

    /**
     * PostToolUse: roda DEPOIS, com o resultado. Aqui só audita. Como não precisa influenciar o agente,
     * devolve async para o loop não esperar.
     */
    private static HookOutput auditar(HookInput input) {
        if (!(input instanceof HookInput.PostToolUseInput pos)) {
            return HookOutput.allow();
        }
        try {
            Files.writeString(AUDITORIA, Instant.now() + " " + pos.toolName() + " " + pos.toolInput() + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return HookOutput.async();
    }
}
