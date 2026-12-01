package br.com.ntconsult.claude.labs.a08p;

import com.anthropic.models.messages.Message;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A régua da aula: custo, tempo e acerto. Sem os três, "qual arquitetura é melhor" não tem resposta,
 * só preferência.
 */
public final class Medir {

    // US$ por milhão de tokens {entrada, saída}, conferido na página Pricing em 19/09/2026.
    // Confira de novo antes de rodar: preço muda, e a conta inteira depende dele.
    private static final Map<String, double[]> TABELA = Map.of(
            "claude-haiku-4-5-20251001", new double[] {1, 5},
            "claude-sonnet-5", new double[] {2, 10},
            "claude-opus-5", new double[] {5, 25});

    // Modelo fora da tabela: a coluna de custo mentiria em silêncio, então ela sai como NaN, de propósito.
    private static final double[] PRECO = TABELA.getOrDefault(Faturei.MODELO, new double[] {Double.NaN, Double.NaN});

    /**
     * O que uma arquitetura gastou. {@link #somar} é synchronized porque o passo 3 chama a API de duas
     * threads ao mesmo tempo, somando na mesma medida.
     */
    public static final class Medida {
        public int chamadas;
        public long entrada;
        public long saida;
        public long ms;

        /**
         * Soma uma resposta. Não há cache neste lab, então entrada é só input_tokens: com cache,
         * cache_creation e cache_read entram com preço diferente (aula 3).
         */
        public synchronized void somar(Message r) {
            chamadas += 1;
            entrada += r.usage().inputTokens();
            saida += r.usage().outputTokens();
        }
    }

    public record Caso(String id, boolean acertou, Medida medida, String detalhe) {}

    private Medir() {}

    public static double custo(Medida m) {
        return (m.entrada * PRECO[0] + m.saida * PRECO[1]) / 1e6;
    }

    public static Medida juntar(List<Medida> medidas) {
        Medida total = new Medida();
        for (Medida m : medidas) {
            total.chamadas += m.chamadas;
            total.entrada += m.entrada;
            total.saida += m.saida;
            total.ms += m.ms;
        }
        return total;
    }

    /** Milissegundos desde um {@code System.nanoTime()} tirado antes. */
    public static long desde(long inicioNanos) {
        return (System.nanoTime() - inicioNanos) / 1_000_000;
    }

    public static String dinheiro(double usd) {
        return String.format(Locale.ROOT, "US$ %.4f", usd);
    }

    public static String segundos(long ms) {
        return String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
    }

    public static void imprimirCasos(String titulo, List<Caso> casos) {
        System.out.println("\n── " + titulo);
        for (Caso c : casos) {
            System.out.println("   " + (c.acertou() ? "✓" : "✗") + " " + c.id() + "  " + c.detalhe());
        }
        Medida m = juntar(casos.stream().map(Caso::medida).toList());
        long acertos = casos.stream().filter(Caso::acertou).count();
        System.out.println("   total: " + acertos + "/" + casos.size() + " certos · " + m.chamadas + " chamadas · "
                + m.entrada + " entrada + " + m.saida + " saída · " + dinheiro(custo(m)) + " · " + segundos(m.ms));
    }

    /** Corta um texto para caber numa linha, trocando quebras de linha por espaço. */
    public static String corte(String texto, int max) {
        String linha = texto.replaceAll("\\s+", " ").strip();
        return linha.length() <= max ? linha : linha.substring(0, max);
    }
}
