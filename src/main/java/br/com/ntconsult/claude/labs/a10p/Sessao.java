package br.com.ntconsult.claude.labs.a10p;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Passo 4 — a sessão nova não é uma janela vazia. Quatro chamadas:
 *
 * <ol>
 *   <li>grava um fato e guarda o session_id;
 *   <li>sessão NOVA, sem --continue: o Claude sabe o fato, e não foi por conversa. Foi a <b>auto memory</b>;
 *   <li>sessão nova com a auto memory desligada: agora ela está vazia;
 *   <li>{@code --resume <id>}: a conversa inteira volta. Outro mecanismo.
 * </ol>
 *
 * <p>A chamada 1 escreve na auto memory do <b>repositório</b> (não da pasta onde o claude abriu). Este
 * passo NÃO apaga nada: lista no fim o que foi escrito, e você apaga. Pode ser a mesma pasta de memória que
 * você usa nos seus outros trabalhos neste repositório.
 */
public class Sessao {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PERGUNTA = "Qual nota eu disse que estava investigando?";

    public static void executar() {
        Instant inicio = Instant.now();

        System.out.println("── 1. gravar um fato\n");
        String bruto = Cli.perguntar("Guarde isto: estou investigando a nota 1043. Responda só 'ok'.",
                "--output-format", "json");
        JsonNode resultado = resultado(bruto);
        String sessao = resultado.path("session_id").asText();
        System.out.println("session_id: " + sessao);
        System.out.println("result: " + resultado.path("result").asText());
        System.out.printf("num_turns: %d | custo US$ %.4f%n", resultado.path("num_turns").asInt(),
                resultado.path("total_cost_usd").asDouble());
        if (sessao.isBlank()) {
            throw new IllegalStateException("A saída não trouxe session_id: " + bruto);
        }

        System.out.println("\n── 2. sessão NOVA (sem --continue) pergunta o fato\n");
        System.out.println(Cli.perguntar(PERGUNTA));
        System.out.println("\nSessão nova, id novo, conversa nenhuma — e ele sabe. Foi a auto memory.");
        listarMemoria(inicio);

        // CLAUDE_CODE_DISABLE_AUTO_MEMORY=1 só vale para este processo: a memória no disco fica como está.
        // É o que o original fazia apagando o MEMORY.md, sem mexer nos seus arquivos.
        Map<String, String> semMemoria = Map.of("CLAUDE_CODE_DISABLE_AUTO_MEMORY", "1");

        System.out.println("\n── 3. sessão nova, com a auto memory desligada\n");
        System.out.println(Cli.perguntar(semMemoria, PERGUNTA));
        System.out.println("\nAgora sim: sessão vazia.");

        System.out.println("\n── 4. --resume " + sessao.substring(0, 8) + " (ainda sem memória)\n");
        System.out.println(Cli.perguntar(semMemoria, PERGUNTA, "--resume", sessao));
        System.out.println("\nO resume traz a conversa inteira (mensagens, tools, resultados). A auto memory traz só o que o "
                + "Claude escolheu anotar, em uma frase, para qualquer sessão nova do repositório.");
        System.out.println("Sessão criada por claude -p fica fora do --continue e do seletor: só volta pelo id.");
    }

    /** {@code --output-format json} traz um objeto (ou, em versões novas, uma lista de eventos): pega o result. */
    private static JsonNode resultado(String bruto) {
        try {
            JsonNode raiz = JSON.readTree(bruto);
            if (raiz.isArray()) {
                for (int i = raiz.size() - 1; i >= 0; i--) {
                    if ("result".equals(raiz.get(i).path("type").asText())) {
                        return raiz.get(i);
                    }
                }
            }
            return raiz;
        } catch (IOException e) {
            throw new IllegalStateException("Saída do claude não é JSON: " + bruto, e);
        }
    }

    /** Mostra a pasta da auto memory e o que mudou nela desde o início do passo, para você apagar depois. */
    private static void listarMemoria(Instant desde) {
        Path pasta = pastaDaMemoria();
        System.out.println("\nauto memory deste repositório: " + pasta);
        if (!Files.isDirectory(pasta)) {
            System.out.println("(a pasta não existe; a memória pode estar em outro lugar nesta versão)");
            return;
        }
        try (Stream<Path> arquivos = Files.list(pasta)) {
            List<Path> novos = arquivos.filter(p -> modificadoDepois(p, desde)).toList();
            if (novos.isEmpty()) {
                System.out.println("(nenhum arquivo mudou durante este passo)");
            }
            for (Path p : novos) {
                System.out.println("  escrito agora: " + p.getFileName());
            }
            if (!novos.isEmpty()) {
                System.out.println("Ao terminar o lab, apague estes arquivos (e tire a linha de MEMORY.md, se ele já existia).");
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean modificadoDepois(Path p, Instant desde) {
        try {
            return Files.getLastModifiedTime(p).toInstant().isAfter(desde);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * ~/.claude/projects/&lt;repositório&gt;/memory: o nome é o caminho da RAIZ do repositório (o diretório
     * que tem .git), com tudo que não é letra ou número trocado por "-". Não é a pasta onde o claude abriu.
     */
    private static Path pastaDaMemoria() {
        Path raiz = Path.of("").toAbsolutePath();
        for (Path p = raiz; p != null; p = p.getParent()) {
            if (Files.exists(p.resolve(".git"))) {
                raiz = p;
                break;
            }
        }
        String nome = raiz.toString().replaceAll("[^A-Za-z0-9]", "-");
        return Path.of(System.getProperty("user.home"), ".claude", "projects", nome, "memory");
    }
}
