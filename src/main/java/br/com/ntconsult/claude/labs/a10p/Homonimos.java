package br.com.ntconsult.claude.labs.a10p;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Passo 3 — skill e comando com o mesmo nome. {@code .claude/skills/rejeicao/SKILL.md} e
 * {@code .claude/commands/rejeicao.md} criam o mesmo {@code /rejeicao}, e cada um manda a resposta
 * começar dizendo quem é. Quando os dois existem, a skill ganha.
 *
 * <p>Para provar que o comando não está quebrado, a pasta da skill é tirada do caminho, a pergunta roda de
 * novo e a pasta volta ao lugar (o {@code finally} garante a volta, mesmo se o claude falhar).
 */
public class Homonimos {

    public static void executar() {
        Path skill = Path.of(Cli.PROJETO, ".claude", "skills", "rejeicao").toAbsolutePath();
        Path desligada = skill.resolveSibling("_rejeicao_off");

        // Sobra de uma execução interrompida no meio: devolve antes de começar.
        if (!Files.exists(skill) && Files.exists(desligada)) {
            mover(desligada, skill);
        }

        System.out.println("── skill e command existem\n");
        System.out.println(Cli.perguntar("/rejeicao 1051", "--allowedTools", "Read"));

        System.out.println("\n── sem a skill (pasta renomeada por alguns segundos)\n");
        mover(skill, desligada);
        try {
            System.out.println(Cli.perguntar("/rejeicao 1051", "--allowedTools", "Read"));
        } finally {
            mover(desligada, skill);
        }

        System.out.println("\nA skill vence quando os dois têm o mesmo nome. Repare também em 'R$ 89,90': veio de "
                + ".claude/rules/valores.md, que tem paths: [\"*.json\"] e só entrou quando o Claude leu o notas.json.");
    }

    private static void mover(Path de, Path para) {
        try {
            Files.move(de, para);
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui mover " + de + " para " + para, e);
        }
    }
}
