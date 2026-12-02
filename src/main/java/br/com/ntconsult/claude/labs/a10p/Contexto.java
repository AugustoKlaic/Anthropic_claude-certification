package br.com.ntconsult.claude.labs.a10p;

/**
 * Passo 2 — a mesma pergunta pelo Claude Code. Ninguém diz onde está o dado: o Claude lê o notas.json
 * sozinho, e a resposta sai no formato do CLAUDE.md (linha {@code NOTA <numero> — <codigo>} e uma frase).
 *
 * <p>Depois a mesma linha com {@code --setting-sources user}, que deixa de fora o CLAUDE.md do projeto e a
 * .claude/rules. Mesmo modelo, mesma pergunta, mesma pasta: o que muda é só qual arquivo de instrução entra.
 */
public class Contexto {

    public static void executar() {
        System.out.println("── com o projeto (CLAUDE.md, rules, settings)\n");
        System.out.println(Cli.perguntar(Api.PERGUNTA, "--allowedTools", "Read"));

        System.out.println("\n── só o nível de usuário (--setting-sources user)\n");
        System.out.println(Cli.perguntar(Api.PERGUNTA, "--allowedTools", "Read", "--setting-sources", "user"));

        System.out.println("\nCompare: sem o CLAUDE.md a resposta perde a linha NOTA <numero> — <codigo> e ganha markdown.");
    }
}
