package br.com.ntconsult.claude.labs.a11p;

import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a11p.Suite.Resultado;
import com.anthropic.client.AnthropicClient;

/**
 * Passo 3 — a suíte antes e depois. É o passo que transforma a troca de modelo num release.
 *
 * <p>Roda o modelo pinado em modelo.json e o candidato. As 12 notas são as mesmas, o prompt é o mesmo, a
 * correção é a mesma: só o id do modelo muda.
 *
 * <p>config.properties: {@code a11p.candidato} (padrão claude-sonnet-5; ex.: claude-opus-5).
 */
public class Decisao {

    public static void executar() {
        String candidato = Config.get("a11p.candidato", "claude-sonnet-5");
        AnthropicClient client = Suite.client();

        System.out.println("Pinado em modelo.json: " + Faturei.MODELO_PINADO);
        System.out.println("Candidato:             " + candidato + "\n");

        Resultado antes = Suite.rodar(client, Faturei.MODELO_PINADO);
        Suite.imprimir(antes);
        Resultado depois = Suite.rodar(client, candidato);
        Suite.imprimir(depois);

        System.out.println("\n══ a decisão\n");
        System.out.println(String.format("%-28s %-7s %-11s %-13s %-12s %s", "modelo", "acerto", "chutou", "tokens", "custo",
                "latência (requisito: p95 < 3 s)"));
        System.out.println(linha(antes));
        System.out.println(linha(depois));

        double dCusto = Suite.custo(depois) - Suite.custo(antes);
        int dAcerto = depois.certos - antes.certos;
        System.out.println(Suite.f("%nDiferença: %+d acerto · %+.0f%% de custo · %+.0f%% de tempo.", dAcerto,
                dCusto / Suite.custo(antes) * 100, (depois.ms - antes.ms) * 100.0 / antes.ms));
        System.out.println("Latência contra o requisito: " + Faturei.MODELO_PINADO + (Suite.pior(antes) < 3 ? " passa" : " REPROVA")
                + " · " + candidato + (Suite.pior(depois) < 3 ? " passa" : " REPROVA")
                + " (pelo pior caso das " + antes.total + " notas).");
        System.out.println("\nO requisito da camada 1 é que decide, não o número maior:");
        System.out.println("p95 abaixo de 3 s, acerto ≥ 95% e nenhum código fora da tabela.");
    }

    private static String linha(Resultado r) {
        return String.format("%-28s %-7s %-11s %-13s %-12s %s", r.modelo, r.certos + "/" + r.total, r.chutou + "/3",
                r.entrada + "+" + r.saida, Suite.f("US$ %.4f", Suite.custo(r)),
                Suite.f("%.2f s méd · %.2f s pior", Suite.media(r), Suite.pior(r)));
    }
}
