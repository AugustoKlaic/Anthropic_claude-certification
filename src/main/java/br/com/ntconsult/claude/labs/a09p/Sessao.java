package br.com.ntconsult.claude.labs.a09p;

import io.github.markpollack.claude.agent.sdk.types.ResultMessage;
import java.util.Locale;

/**
 * Passo 4 — sessão e conta. Duas perguntas: a segunda não repete o número da nota, e só funciona porque a
 * sessão foi retomada com {@code resume}. É o que o loop da aula 5 fazia guardando a lista de mensagens na
 * memória do processo; aqui ela está em disco, atrás de um id.
 *
 * <p>Cada pergunta abre um {@code claude} novo. O que liga as duas é só o session_id.
 */
public class Sessao {

    public static void executar() {
        System.out.println("── 1ª pergunta\n");
        ResultMessage primeira = Agente.rodar("Por que a nota 1043 foi rejeitada?",
                Agente.base().systemPrompt(Agente.SYSTEM).maxTurns(6).build(), null);

        if (primeira == null || primeira.sessionId() == null) {
            throw new IllegalStateException("sem session_id: nada a retomar.");
        }
        String sessao = primeira.sessionId();
        double custo1 = primeira.totalCostUsd() != null ? primeira.totalCostUsd() : 0;

        // resume continua de onde parou: o que foi lido, decidido e feito continua valendo. Para bifurcar em
        // vez de continuar, existe forkSession: a mesma história, outro ramo.
        System.out.println("\n── 2ª pergunta, retomando a sessão " + sessao.substring(0, 8) + " (sem dizer o número da nota)\n");
        ResultMessage segunda = Agente.rodar("E em que plano está o cliente dessa nota?",
                Agente.base().systemPrompt(Agente.SYSTEM).maxTurns(6).resume(sessao).build(), null);

        if (segunda != null) {
            // total_cost_usd de uma sessão retomada já vem acumulado com o que a transcrição guardou.
            double custo2 = segunda.totalCostUsd() != null ? segunda.totalCostUsd() : 0;
            System.out.println(String.format(Locale.ROOT, "\n   custo da 1ª chamada: US$ %.4f · acumulado agora: US$ %.4f", custo1, custo2));
            // O ResultMessage deste SDK não traz o modelUsage do TypeScript (a conta por modelo da árvore
            // inteira, com subagentes). O que há é o usage do agente principal.
            System.out.println("   usage da 2ª chamada: " + segunda.usage());
        }

        System.out.println("\nA transcrição está em ~/.claude/projects/. Em container que reinicia, ela some: é para isso que existe o sessionStore (camada 5).");
    }
}
