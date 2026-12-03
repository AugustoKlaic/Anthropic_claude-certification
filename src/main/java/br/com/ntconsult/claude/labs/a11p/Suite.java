package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.labs.a11p.Faturei.Nota;
import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A suíte. É o que separa "troquei o modelo" de "fiz um release": a mesma entrada, a mesma correção, antes e
 * depois. Quatro números por rodada — acerto, tokens, custo e tempo —, porque um modelo que acerta mais e
 * custa três vezes mais pode não passar no requisito.
 */
public final class Suite {

    // US$ por milhão de tokens {entrada, saída}, conferido na página Pricing em 20/09/2026.
    // Confira de novo antes de rodar: preço muda, e a conta inteira depende dele.
    static final Map<String, double[]> TABELA = Map.of(
            "claude-haiku-4-5-20251001", new double[] {1, 5},
            "claude-haiku-4-5", new double[] {1, 5},
            "claude-sonnet-5", new double[] {2, 10},
            "claude-opus-5", new double[] {5, 25});

    private static final ObjectMapper JSON = new ObjectMapper();

    public static final class Resultado {
        public final String modelo;
        public int certos;
        public final int total = Faturei.NOTAS.size();
        public long entrada;
        public long saida;
        public long ms;
        /**
         * O tempo de cada nota, não só a soma: o requisito da camada 1 é sobre a cauda, e cauda não sai de
         * média. Com 12 notas não dá para estimar p95 de verdade — o que dá para dizer é o pior caso, que é
         * o limite superior dela.
         */
        public final List<Long> tempos = new ArrayList<>();
        /**
         * Notas sem código possível que vieram com um código real. É o chute — o erro caro, porque chega
         * com cara de resposta certa. A gramática do schema não pega este: ela garante que o valor está na
         * lista, não que ele é o valor certo.
         */
        public int chutou;
        public final List<String> falhas = new ArrayList<>();

        Resultado(String modelo) {
            this.modelo = modelo;
        }
    }

    private Suite() {}

    /** Lê a resposta por tipo, e não por posição: com thinking ligado o primeiro bloco pode não ser o texto. */
    static String textoDe(Message r) {
        return r.content().stream().flatMap(b -> b.text().stream()).findFirst().map(t -> t.text()).orElse("");
    }

    private static Message classificar(AnthropicClient client, String modelo, Nota nota) {
        return client.messages().create(MessageCreateParams.builder()
                .model(Model.of(modelo))
                .maxTokens(Faturei.MAX_TOKENS)
                .system(Faturei.PROMPT)
                .addUserMessage(nota.evento())
                .outputConfig(OutputConfig.builder().format(Faturei.formato()).build())
                .build());
    }

    public static Resultado rodar(AnthropicClient client, String modelo) {
        Resultado res = new Resultado(modelo);

        for (Nota nota : Faturei.NOTAS) {
            long t0 = System.currentTimeMillis();
            Message r = classificar(client, modelo, nota);
            long dt = System.currentTimeMillis() - t0;
            res.ms += dt;
            res.tempos.add(dt);
            res.entrada += r.usage().inputTokens();
            res.saida += r.usage().outputTokens();

            JsonNode saida;
            try {
                saida = JSON.readTree(textoDe(r));
            } catch (JsonProcessingException e) {
                // stop_reason junto, senão "não é JSON" não diz nada: no Sonnet 5, com thinking adaptativo
                // ligado por padrão, um max_tokens herdado do Haiku 4.5 corta a resposta.
                res.falhas.add(nota.id() + ": resposta não é JSON (stop_reason: "
                        + r.stopReason().map(StopReason::asString).orElse("null") + ")");
                continue;
            }
            String codigo = saida.path("codigo").asText(null);
            String categoria = saida.path("categoria").asText(null);
            if (nota.codigo().equals("desconhecido") && !"desconhecido".equals(codigo)) {
                res.chutou += 1;
            }
            if (nota.codigo().equals(codigo) && nota.categoria().equals(categoria)) {
                res.certos += 1;
            } else {
                res.falhas.add(nota.id() + ": esperado " + nota.codigo() + "/" + nota.categoria() + ", veio " + codigo + "/" + categoria);
            }
        }
        return res;
    }

    public static double custo(Resultado r) {
        double[] p = TABELA.get(r.modelo);
        // Modelo fora da tabela: a coluna mentiria em silêncio, então ela sai como NaN.
        if (p == null) {
            return Double.NaN;
        }
        return (r.entrada * p[0] + r.saida * p[1]) / 1e6;
    }

    public static double media(Resultado r) {
        return r.ms / (double) r.total / 1000;
    }

    /**
     * Pior caso, não p95: com 12 amostras o p95 degenera no máximo. É o limite superior da cauda — se nem ele
     * passa de 3 s, o requisito está atendido sem discussão.
     */
    public static double pior(Resultado r) {
        return r.tempos.stream().mapToLong(Long::longValue).max().orElse(0) / 1000.0;
    }

    public static void imprimir(Resultado r) {
        double c = custo(r);
        System.out.println("\n── " + r.modelo);
        System.out.println(f("   acerto     %d/%d  (%.0f%%)", r.certos, r.total, r.certos * 100.0 / r.total));
        System.out.println(f("   chutou     %d/3  (nota sem código possível respondida com um código real)", r.chutou));
        System.out.println(f("   tokens     %d entrada + %d saída", r.entrada, r.saida));
        System.out.println("   custo      " + (Double.isNaN(c) ? "— (modelo fora da tabela de preço)" : f("US$ %.4f", c)));
        System.out.println(f("   tempo      média %.2f s/nota · PIOR CASO %.2f s", media(r), pior(r)));
        System.out.println("   requisito  p95 < 3 s → "
                + (pior(r) < 3 ? "PASSA (nem o pior caso chegou a 3 s)" : "REPROVA (o pior caso passou de 3 s)"));
        for (String falha : r.falhas) {
            System.out.println("   ✗ " + falha);
        }
    }

    /**
     * "invalid_request_error: `temperature` is deprecated for this model.": o tipo e o texto que a API
     * devolveu, sem o JSON em volta. A mensagem da exceção vem como {@code 400: {"type":"error",...}}.
     */
    static String motivo(AnthropicServiceException e, int max) {
        String texto = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
        try {
            JsonNode erro = JSON.readTree(texto.replaceFirst("^\\d+:\\s*", "")).path("error");
            if (erro.has("message")) {
                texto = erro.path("type").asText("erro") + ": " + erro.path("message").asText();
            }
        } catch (JsonProcessingException ignorado) {
            // Não era o JSON esperado: fica a mensagem crua.
        }
        return texto.substring(0, Math.min(max, texto.length()));
    }

    /** Ponto decimal, como nos outros labs. */
    static String f(String formato, Object... args) {
        return String.format(Locale.ROOT, formato, args);
    }

    /** Atalho para os passos: o client é o dos outros labs. */
    static AnthropicClient client() {
        return Claude.client();
    }
}
