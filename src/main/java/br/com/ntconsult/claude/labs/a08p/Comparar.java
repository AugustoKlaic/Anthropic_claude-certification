package br.com.ntconsult.claude.labs.a08p;

import static br.com.ntconsult.claude.labs.a08p.Faturei.MODELO;
import static br.com.ntconsult.claude.labs.a08p.Faturei.TICKETS;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a08p.Medir.Caso;
import br.com.ntconsult.claude.labs.a08p.Medir.Medida;
import com.anthropic.client.AnthropicClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Passo 4 — as duas arquiteturas lado a lado, repetidas. Uma rodada só não mostra o ponto: a diferença
 * que importa é a VARIAÇÃO. O workflow faz o mesmo número de chamadas toda vez; o agente, não.
 *
 * <p>config.properties: a08p.repetir (padrão 3). É o passo mais caro do lab: 6 passadas pela fila.
 */
public class Comparar {

    private record Rodada(int acertos, int chamadas, double custo, double s) {}

    public static void executar() {
        int repetir = Integer.parseInt(Config.get("a08p.repetir", "3"));
        AnthropicClient client = Claude.client();
        int n = TICKETS.size();
        System.out.println("Comparação · " + MODELO + " · " + n + " tickets · " + repetir + " rodadas de cada (a08p.repetir muda)\n");

        List<Rodada> w = medir("workflow", repetir, () -> Workflow.rodar(client, TICKETS));
        List<Rodada> a = medir("agente", repetir, () -> Agente.rodar(client, TICKETS, false));

        System.out.println();
        System.out.println(String.format("%-13s%-8s%-8s%-10s%-12s%s", "arquitetura", "acerto", "faixa", "chamadas", "custo méd.", "tempo méd."));
        System.out.println(linha("workflow", w, n));
        System.out.println(linha("agente", a, n));
        System.out.println("\nA coluna que responde à pergunta da aula é \"chamadas\": veja se ela é um número só no");
        System.out.println("workflow e uma faixa no agente. É por isso que um dá para orçar e o outro, não.");
    }

    private static List<Rodada> medir(String nome, int repetir, Supplier<List<Caso>> rodar) {
        List<Rodada> rodadas = new ArrayList<>();
        for (int i = 1; i <= repetir; i++) {
            Rodada r = resumir(rodar.get());
            System.out.println(String.format(Locale.ROOT, "   %s · rodada %d: %d/%d certos · %d chamadas · US$ %.4f · %.1f s",
                    nome, i, r.acertos(), TICKETS.size(), r.chamadas(), r.custo(), r.s()));
            rodadas.add(r);
        }
        return rodadas;
    }

    private static Rodada resumir(List<Caso> casos) {
        Medida m = Medir.juntar(casos.stream().map(Caso::medida).toList());
        return new Rodada((int) casos.stream().filter(Caso::acertou).count(), m.chamadas, Medir.custo(m), m.ms / 1000.0);
    }

    private static double media(List<Double> ns) {
        return ns.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
    }

    private static String faixa(List<Integer> ns) {
        int min = ns.stream().mapToInt(Integer::intValue).min().orElse(0);
        int max = ns.stream().mapToInt(Integer::intValue).max().orElse(0);
        return min == max ? String.valueOf(min) : min + "–" + max;
    }

    private static String linha(String nome, List<Rodada> rs, int n) {
        List<Integer> acertos = rs.stream().map(Rodada::acertos).collect(Collectors.toList());
        List<Integer> chamadas = rs.stream().map(Rodada::chamadas).collect(Collectors.toList());
        return String.format(Locale.ROOT, "%-13s%-8s%-8s%-10s%-12s%.1f s",
                nome,
                String.format(Locale.ROOT, "%.1f/%d", media(acertos.stream().map(Integer::doubleValue).toList()), n),
                faixa(acertos),
                faixa(chamadas),
                String.format(Locale.ROOT, "US$ %.4f", media(rs.stream().map(Rodada::custo).toList())),
                media(rs.stream().map(Rodada::s).toList()));
    }
}
