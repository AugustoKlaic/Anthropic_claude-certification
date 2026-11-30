package br.com.ntconsult.claude.labs.a07p;

import static br.com.ntconsult.claude.labs.a07p.Faturei.MODELO;

import br.com.ntconsult.claude.commons.Claude;
import br.com.ntconsult.claude.commons.Config;
import br.com.ntconsult.claude.labs.a07p.Loop.Corrida;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.MessageCountTokensParams;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Passo 1 — a curva, sem nenhuma alavanca. O conciliador trata N notas, uma volta por nota, e mede o
 * contexto a cada volta. É a camada 1 do desenho, com os números da sua conta em vez dos de exemplo.
 *
 * <p>config.properties: a07p.notas (padrão 8) e a07p.tamanho (padrão 12, o tamanho do evento da SEFAZ).
 */
public class Crescer {

    public static void executar() {
        int n = Integer.parseInt(Config.get("a07p.notas", "8"));
        int tamanho = Integer.parseInt(Config.get("a07p.tamanho", "12"));
        List<Faturei.Nota> notas = Faturei.notas(n);
        AnthropicClient client = Claude.client();

        // Antes de gastar: quanto custa UM evento da SEFAZ? count_tokens é gratuito.
        long umEvento = client.beta().messages().countTokens(MessageCountTokensParams.builder()
                .model(MODELO)
                .addUserMessage(Faturei.eventoSefaz(notas.get(0).numero(), tamanho))
                .build()).inputTokens();
        System.out.println("um evento da SEFAZ: ~" + umEvento + " tokens (a07p.tamanho=" + tamanho + ")");
        System.out.println(n + " notas → " + n + " voltas, e cada volta reenvia tudo o que veio antes.\n");

        Corrida c = Loop.rodar(client, Loop.Opcoes.de(
                        "Concilie estas notas rejeitadas, uma de cada vez: "
                                + notas.stream().map(Faturei.Nota::numero).collect(Collectors.joining(", ")) + ".",
                        tamanho, n + 4)
                .aoAndar(v -> System.out.println(String.format(Locale.ROOT, "volta %2d: contexto %7d tokens · %s",
                        v.n(), v.entrada(), v.texto()))));

        Loop.tabela(c);

        // A frase que a aula quer: o que se paga não é o contexto final, é a soma de todas as voltas.
        double crescimento = c.voltas().size() > 1 ? (double) c.contextoFinal() / c.voltas().get(0).entrada() : 1;
        System.out.println(String.format(Locale.ROOT, "\nda 1ª à última volta o contexto cresceu %.1f×,", crescimento));
        System.out.println(String.format(Locale.ROOT, "e a entrada cobrada (%d) é %.1f× o contexto final.",
                c.entradaTotal(), (double) c.entradaTotal() / c.contextoFinal()));
    }
}
