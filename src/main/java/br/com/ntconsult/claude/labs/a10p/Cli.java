package br.com.ntconsult.claude.labs.a10p;

import br.com.ntconsult.claude.commons.Config;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Roda {@code claude -p ...} de dentro de {@code claude-code/a10p}, que é o "repositório do Faturei em
 * miniatura" (CLAUDE.md, .claude/rules, skill e command). O diretório de trabalho é o que decide quais
 * arquivos de instrução o Claude Code carrega, então ele é fixado aqui.
 *
 * <p>No original os passos 2 a 4 usavam o login do Claude Code. Aqui a chave do config.properties vai para o
 * processo, então todos os passos cobram na mesma conta da API.
 */
final class Cli {

    /** Mesmo modelo no passo 1 (API) e nos passos 2 a 4 (Claude Code). a10p.modelo troca. */
    static final String MODELO = Config.get("a10p.modelo", "claude-haiku-4-5-20251001");

    static final String PROJETO = "claude-code/a10p";

    private Cli() {}

    static File pasta() {
        return Path.of(PROJETO).toAbsolutePath().toFile();
    }

    /** {@code claude -p <pergunta> --model <MODELO> <extras...>}; devolve o que saiu no stdout. */
    static String perguntar(String pergunta, String... extras) {
        return perguntar(Map.of(), pergunta, extras);
    }

    /** O mesmo, com variáveis de ambiente a mais só para esse processo. */
    static String perguntar(Map<String, String> ambiente, String pergunta, String... extras) {
        List<String> comando = new ArrayList<>(List.of("claude", "-p", pergunta, "--model", MODELO));
        comando.addAll(List.of(extras));

        System.out.println("$ " + exibir(comando) + "\n");
        ProcessBuilder pb = new ProcessBuilder(comando).directory(pasta()).redirectErrorStream(true);
        // A mesma chave dos outros labs, só para este processo. Sem ela o claude cairia no login do
        // claude.ai, que pode nem existir nesta máquina ("Not logged in").
        Config.get("anthropic.api-key").ifPresent(chave -> pb.environment().put("ANTHROPIC_API_KEY", chave));
        pb.environment().putAll(ambiente);
        try {
            Process p = pb.start();
            // O "< /dev/null" do original: sem fechar o stdin o claude -p espera mais entrada.
            p.getOutputStream().close();
            String saida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            int codigo = p.waitFor();
            if (codigo != 0) {
                throw new IllegalStateException("claude terminou com código " + codigo + ":\n" + saida);
            }
            return saida;
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui abrir o 'claude'. Ele está instalado e no PATH?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Só para o eco na tela: aspas em volta do que tem espaço. */
    private static String exibir(List<String> comando) {
        StringBuilder sb = new StringBuilder();
        for (String parte : comando) {
            sb.append(parte.contains(" ") ? "\"" + parte + "\"" : parte).append(' ');
        }
        return sb.toString().strip();
    }
}
